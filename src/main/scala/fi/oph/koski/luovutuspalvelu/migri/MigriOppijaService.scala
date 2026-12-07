package fi.oph.koski.luovutuspalvelu.migri

import fi.oph.koski.config.{Environment, KoskiApplication}
import fi.oph.koski.henkilo.{LaajatOppijaHenkilöTiedot, OppijaHenkilö}
import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.koskiuser.KoskiSpecificSession
import fi.oph.koski.log.{AuditLog, KoskiAuditLogMessage, KoskiAuditLogMessageField, KoskiOperation}
import fi.oph.koski.schema.{Opiskeluoikeus, Oppija}
import fi.oph.koski.suoritusjako.common.OpiskeluoikeusFacade

class MigriOppijaService(application: KoskiApplication) {
  // YKI-tietoja ei vielä luovuteta tuotannossa: ykitiedot-parametri jätetään siellä huomiotta.
  protected def ykitiedotKäytössä: Boolean = !Environment.isProdEnvironment(application.config)

  // Opiskeluoikeudet haetaan järjestelmäsessiolla kuten muissa luovutuspalvelun rajapinnoissa; ConvertMigriSchema
  // päättää, mitä Migrille palautetaan. Kutsujan sessiota käytetään henkilöhakuun ja auditlokiin.
  private implicit val katselija: KoskiSpecificSession = KoskiSpecificSession.systemKatselijaUser

  private val opiskeluoikeusFacade = new OpiskeluoikeusFacade[Opiskeluoikeus](
    application,
    fetchYtrWithConverter = Some(identity),
    fetchVirtaWithConverter = Some(identity)
  )

  private lazy val kaikkiOpiskeluoikeudenTyypit: Seq[String] = {
    val koodisto = application.koodistoViitePalvelu
    koodisto.getKoodistoKoodiViitteet(koodisto.getLatestVersionRequired("opiskeluoikeudentyyppi")).map(_.koodiarvo)
  }

  def findByOid(oid: String, ykitiedot: Boolean)(koskiSession: KoskiSpecificSession): Either[HttpStatus, MigriOppija] =
    if (ykitiedot && ykitiedotKäytössä) {
      ykiOppija(application.henkilöRepository.findByOid(oid, findMasterIfSlaveOid = true))(koskiSession)
    } else {
      application.henkilöRepository.findByOid(oid, findMasterIfSlaveOid = true)
        .toRight(notFound(oid))
        .flatMap(henkilö => koskiOppija(henkilö, henkilö.oid)(koskiSession))
    }

  def findByHetu(hetu: String, ykitiedot: Boolean)(koskiSession: KoskiSpecificSession): Either[HttpStatus, MigriOppija] =
    if (ykitiedot && ykitiedotKäytössä) {
      ykiOppija(application.henkilöRepository.opintopolku.findByHetu(hetu))(koskiSession)
    } else {
      application.henkilöRepository.findByHetuOrCreateIfInYtrOrVirta(hetu, userForAccessChecks = Some(koskiSession))
        .toRight(notFound("(hetu)"))
        .flatMap(henkilö => koskiOppija(henkilö, "(hetu)")(koskiSession))
    }

  private def koskiOppija(henkilö: OppijaHenkilö, tunniste: String)(koskiSession: KoskiSpecificSession): Either[HttpStatus, MigriOppija] =
    opiskeluoikeusFacade.haeOpiskeluoikeudet(henkilö.oid, kaikkiOpiskeluoikeudenTyypit)
      .left.map(status => if (status.statusCode == 404) notFound(tunniste) else status)
      .flatMap { raw =>
        val oppija = Oppija(application.henkilöRepository.oppijaHenkilöToTäydellisetHenkilötiedot(henkilö), raw.opiskeluoikeudet)
        ConvertMigriSchema.convert(oppija).toRight(notFound(tunniste))
      }
      .map { oppija =>
        auditLogOpiskeluoikeusKatsominen(henkilö.oid)(koskiSession)
        oppija
      }

  private def ykiOppija(henkilö: Option[LaajatOppijaHenkilöTiedot])(koskiSession: KoskiSpecificSession): Either[HttpStatus, MigriOppija] =
    henkilö
      .toRight(notFound)
      .flatMap { h =>
        val opiskeluoikeudet = application.opiskeluoikeusRepository.findByOppija(h, useVirta = false, useYtr = false).getIgnoringWarnings
        val täydellisetHenkilötiedot = application.henkilöRepository.oppijaHenkilöToTäydellisetHenkilötiedot(h)
        ConvertMigriSchema.convertYki(täydellisetHenkilötiedot, opiskeluoikeudet).toRight(notFound)
      }
      .map { oppija =>
        auditLogOpiskeluoikeusKatsominen(oppija.henkilö.oid)(koskiSession)
        oppija
      }

  private def auditLogOpiskeluoikeusKatsominen(oppijaOid: String)(koskiSession: KoskiSpecificSession): Unit =
    AuditLog.log(KoskiAuditLogMessage(
      KoskiOperation.OPISKELUOIKEUS_KATSOMINEN,
      koskiSession,
      Map(KoskiAuditLogMessageField.oppijaHenkiloOid -> oppijaOid)
    ))

  private def notFound: HttpStatus = KoskiErrorCategory.notFound.oppijaaEiLöydyTaiEiOikeuksia()

  private def notFound(tunniste: String): HttpStatus = KoskiErrorCategory.notFound.oppijaaEiLöydyTaiEiOikeuksia(
    "Oppijaa " + tunniste + " ei löydy tai käyttäjällä ei ole oikeuksia tietojen katseluun."
  )
}
