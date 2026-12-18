package fi.oph.koski.luovutuspalvelu.sdg

import fi.oph.koski.config.{Environment, KoskiApplication}
import fi.oph.koski.executors.GlobalExecutionContext
import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.koskiuser.KoskiSpecificSession
import fi.oph.koski.log._
import fi.oph.koski.suoritusjako.common.{OpiskeluoikeusFacade}

import scala.util.control.NonFatal

class SdgService(application: KoskiApplication) extends GlobalExecutionContext with Logging {
  private val opiskeluoikeusFacade = new OpiskeluoikeusFacade[SdgOpiskeluoikeus](
    application,
    Some(SdgYlioppilastutkinnonOpiskeluoikeus.fromKoskiSchema(application.organisaatioRepository)),
    Some(SdgKorkeakoulunOpiskeluoikeus.fromKoskiSchema)
  )

  // Palautettavat tiedot rajataan SDG-skeemalla, joten haku tehdään OPH-katselijan järjestelmäsessiolla kuten
  // Kela- ja Suomi.fi-rajapinnoissa. Kutsujan sessiota käytetään auditlokitukseen.
  private val systemSession: KoskiSpecificSession = KoskiSpecificSession.systemKatselijaUser

  // Valintatietoja ei vielä luovuteta tuotannossa: valintatiedot-parametri jätetään siellä huomiotta.
  protected def valintatiedotKäytössä: Boolean = !Environment.isProdEnvironment(application.config)

  def findOppijaByHetu(hetu: String, requestedQueryParams: SdgQueryParams)
    (sdgSession: KoskiSpecificSession): Either[HttpStatus, SdgOppija] = {

    val queryParams = requestedQueryParams.copy(
      withValintatiedot = requestedQueryParams.withValintatiedot && valintatiedotKäytössä
    )

    // Henkilö, jonka opinnot ovat vain Virrassa tai YTR:ssä, ei välttämättä ole oppijanumerorekisterissä.
    application.henkilöRepository.findByHetuOrCreateIfInYtrOrVirta(hetu) match {
      case Some(o) =>
        for {
          oppija <- findPalautettavaOppija(o.oid, queryParams)
            .left.flatMap(status => oppijaIlmanOpiskeluoikeuksia(o.oid, queryParams, status))
          valintatiedot <- haeValintatiedot(oppija.henkilö.oid, queryParams)
        } yield {
          auditLogOppijaHaku(oppija.henkilö.oid)(sdgSession)
          oppija.copy(valintatiedot = valintatiedot)
        }
      case None => Left(KoskiErrorCategory.notFound.oppijaaEiLöydyHetulla())
    }
  }

  private def oppijaIlmanOpiskeluoikeuksia(
    oppijaOid: String,
    queryParams: SdgQueryParams,
    status: HttpStatus
  ): Either[HttpStatus, SdgOppija] =
    if (queryParams.withValintatiedot && status.statusCode == 404) {
      application.opintopolkuHenkilöFacade.findMasterOppija(oppijaOid)
        .map(henkilö => SdgOppija(henkilö = SdgHenkilo.fromOppijaHenkilö(henkilö), opiskeluoikeudet = Nil))
        .toRight(status)
    } else {
      Left(status)
    }

  private def haeValintatiedot(oppijaOid: String, queryParams: SdgQueryParams): Either[HttpStatus, Option[SdgValintatieto]] =
    if (!queryParams.withValintatiedot) {
      Right(None)
    } else {
      try {
        application.ovaraClient.fetchOpiskelijavalintatiedot(oppijaOid)
          .map(raw => Some(SdgValintatieto.from(raw.map(application.opiskelijavalintatietoConverter.convert))))
      } catch {
        case NonFatal(e) =>
          logger.error(e)("Valintatietojen käsittelyssä tapahtui odottamaton virhe")
          Left(KoskiErrorCategory.internalError("Valintatietojen käsittelyssä tapahtui odottamaton virhe."))
      }
    }

  private def findPalautettavaOppija(
    oppijaOid: String,
    queryParams: SdgQueryParams
  ): Either[HttpStatus, SdgOppija] = {

    val sdgOppija = opiskeluoikeusFacade.haeOpiskeluoikeudet(oppijaOid, SdgSchema.schemassaTuetutOpiskeluoikeustyypit, useDownloadedYtr = false)(systemSession)
      .map(rawOppija => SdgOppija(
        henkilö = SdgHenkilo.fromOppijaHenkilö(rawOppija.henkilö),
        opiskeluoikeudet = suodataPalautettavatSuoritukset(rawOppija.opiskeluoikeudet, queryParams)
          .toList
      ))

    sdgOppija
  }

  private def suodataPalautettavatSuoritukset(
    opiskeluoikeudet: Seq[SdgOpiskeluoikeus],
    queryParams: SdgQueryParams
  ): Seq[SdgOpiskeluoikeus] = {
    opiskeluoikeudet
      .map { opiskeluoikeus =>
        val suoritukset = opiskeluoikeus.suoritukset
          .filter(josYOTutkintoNiinVahvistettu)
          .filter(suoritus => !queryParams.onlyVahvistetut || suoritus.vahvistus.isDefined)
          .map(josYOTutkintoNiinVainTodistuksellaOlevatKoesuoritukset)
          .map { suoritus =>
            if (queryParams.withOsasuoritukset) {
              suoritus
            }
            else {
              suoritus.withOsasuoritukset(None)
            }
          }

        opiskeluoikeus.withSuoritukset(suoritukset)
      }
      .filter(_.suoritukset.nonEmpty)
  }

  private def josYOTutkintoNiinVainTodistuksellaOlevatKoesuoritukset(s: SdgSuoritus): SdgSuoritus = {
    s match {
      case s: SdgYlioppilastutkinnonSuoritus =>
        val filteredOsasuoritukset = s.osasuoritukset.map(_.filter { x =>
          x.suoritusMukanaTodistuksella.forall(_ == true)
        })
        s.copy(osasuoritukset = filteredOsasuoritukset)
      case _ => s
    }
  }

  private def josYOTutkintoNiinVahvistettu(s: SdgSuoritus): Boolean = {
    s match {
      case s: SdgYlioppilastutkinnonSuoritus
      => s.vahvistus.isDefined
      case _
      => true
    }
  }

  private def auditLogOppijaHaku(oppijaOid: String)(sdgSession: KoskiSpecificSession): Unit =
    AuditLog.log(KoskiAuditLogMessage(
      KoskiOperation.SDG_OPISKELUOIKEUS_HAKU,
      sdgSession,
      Map(KoskiAuditLogMessageField.oppijaHenkiloOid -> oppijaOid)
    ))
}
