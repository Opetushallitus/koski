package fi.oph.koski.luovutuspalvelu.omadataoauth2

import fi.oph.koski.config.KoskiApplication
import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.koskiuser.KoskiSpecificSession
import fi.oph.koski.ovara.{OvaraClient, OvaraOpiskelijavalintatieto}
import fi.oph.koski.log.KoskiAuditLogMessageField.{omaDataKumppani, omaDataOAuth2Scope, oppijaHenkiloOid}
import fi.oph.koski.log.KoskiOperation.{KANSALAINEN_MYDATA_LISAYS, KANSALAINEN_MYDATA_POISTO, KoskiOperation, OAUTH2_ACCESS_TOKEN_LUONTI, OAUTH2_KATSOMINEN_AKTIIVISET_JA_PAATTYNEET_OPINNOT, OAUTH2_KATSOMINEN_KAIKKI_TIEDOT, OAUTH2_KATSOMINEN_KAIKKI_TIEDOT_JA_VALINTATIEDOT, OAUTH2_KATSOMINEN_SUORITETUT_TUTKINNOT}
import fi.oph.koski.log.{AuditLog, KoskiAuditLogMessage, Logging}
import fi.oph.koski.luovutuspalvelu.omadataoauth2.OmaDataOAuth2ErrorType.invalid_request
import fi.oph.koski.luovutuspalvelu.omadataoauth2.OmaDataOAuth2Security.generateSecret
import fi.oph.koski.schema.{LocalizedString, Opiskeluoikeus, Oppija, TäydellisetHenkilötiedot}
import fi.oph.koski.util.ChainingSyntax.eitherChainingOps
import scala.util.control.NonFatal

class OmaDataOAuth2Service(oauth2Repository: OmaDataOAuth2Repository, val application: KoskiApplication) extends Logging with OmaDataOAuth2Config {

  val ovaraClient: OvaraClient = application.ovaraClient
  var overridenCreateResultForUnitTests: Option[Either[OmaDataOAuth2Error, String]] = None

  def create(
    clientId: String,
    scope: String,
    codeChallenge: String,
    redirectUri: String,
    koskiSession: KoskiSpecificSession
  ): Either[OmaDataOAuth2Error, String] = {

    val codeChallengeExists = oauth2Repository.getByCodeChallenge(codeChallenge, clientId).isDefined

    val tokenDurationMinutes = getTokenDurationMinutes(clientId)

    overridenCreateResultForUnitTests match {
      case Some(overridenResult) =>
        overridenResult
      case _ if codeChallengeExists =>
        val error = OmaDataOAuth2Error(invalid_request, "Invalid code challenge")
        logger.warn(s"${error.getLoggedErrorMessage}, same code challenge already used by client")
        Left(error)
      case _ =>
        val code = generateSecret

        oauth2Repository.create(code, koskiSession.oid, clientId, scope, codeChallenge, redirectUri, tokenDurationMinutes)
          .tap(_ =>
            AuditLog.log(KoskiAuditLogMessage(KANSALAINEN_MYDATA_LISAYS, koskiSession, Map(
              oppijaHenkiloOid -> koskiSession.oid,
              omaDataKumppani -> clientId,
              omaDataOAuth2Scope -> scope
            ))))
          .map(_ => code)
    }
  }

  def createAccessTokenForCode(
    code: String,
    expectedClientId: String,
    expectedCodeChallenge: String,
    expectedRedirectUri: Option[String],
    koskiSession: KoskiSpecificSession,
    allowedScopes: Set[String]
  ): Either[OmaDataOAuth2Error, AccessTokenInfo] = {
    oauth2Repository.createAccessTokenForCode(code, expectedClientId, expectedCodeChallenge, expectedRedirectUri, allowedScopes)
      .tap(response =>
        AuditLog.log(KoskiAuditLogMessage(OAUTH2_ACCESS_TOKEN_LUONTI, koskiSession, Map(
          oppijaHenkiloOid -> response.oppijaOid,
          omaDataKumppani -> expectedClientId,
          omaDataOAuth2Scope -> response.scope
        )))
      )
  }

  def getByAccessToken(
    accessToken: String,
    expectedClientId: String,
    allowedScopes: Set[String]
  ): Either[OmaDataOAuth2Error, AccessTokenInfo] = {
    oauth2Repository.getByAccessToken(accessToken, expectedClientId, allowedScopes)
  }

  private def auditoituKatsominen[T](
    operation: KoskiOperation,
    kumppaniSession: KoskiSpecificSession,
    oppijaOid: String,
    scope: String
  )(haku: => Either[HttpStatus, T]): Either[HttpStatus, T] = {
    val tulos = haku
    AuditLog.log(KoskiAuditLogMessage(operation, kumppaniSession, Map(
      oppijaHenkiloOid -> oppijaOid,
      omaDataKumppani -> kumppaniSession.user.username,
      omaDataOAuth2Scope -> scope
    )))
    tulos
  }

  def findSuoritetutTutkinnot(oppijaOid: String, scope: String, overrideSession: KoskiSpecificSession, tokenExpirationTime: String)(kumppaniSession: KoskiSpecificSession): Either[HttpStatus, OmaDataOAuth2SuoritetutTutkinnot] =
    auditoituKatsominen(OAUTH2_KATSOMINEN_SUORITETUT_TUTKINNOT, kumppaniSession, oppijaOid, scope) {
      application.suoritetutTutkinnotService.findSuoritetutTutkinnotOppija(
        oppijaOid,
        merkitseSuoritusjakoTehdyksi = false
      )(overrideSession).map(oppija => {
        OmaDataOAuth2SuoritetutTutkinnot(
          henkilö = OmaDataOAuth2Henkilötiedot(oppija.henkilö, scope),
          opiskeluoikeudet = oppija.opiskeluoikeudet,
          tokenInfo = OmaDataOAuth2TokenInfo(scope, tokenExpirationTime)
        )
      })
    }

  def getActiveRows(session: KoskiSpecificSession): Seq[OmaDataOAuth2JakoItem] = {

    application.henkilöRepository.findByOid(session.oid, findMasterIfSlaveOid = true).map(_.kaikkiOidit).toSeq.flatMap(kaikkiOidit =>
      oauth2Repository.getActiveRows(kaikkiOidit).map(r => OmaDataOAuth2JakoItem(
        codeSHA256 = r.codeSHA256,
        clientId = r.clientId,
        clientName = getClientName(r.clientId),
        expirationDate = r.voimassaAsti.toLocalDateTime,
        creationDate = r.luotu.toLocalDateTime,
        scope = r.scope
      ))
    )
  }

  def revokeConsent(session: KoskiSpecificSession, codeSHA256: String): HttpStatus = {
    val row = oauth2Repository.getBySHA256(codeSHA256)
    val allOids = application.henkilöRepository.findByOid(session.oid, findMasterIfSlaveOid = true).map(_.kaikkiOidit).getOrElse(Nil)
    row match {
      case None => OmaDataOAuth2Error(OmaDataOAuth2ErrorType.invalid_request, "No consent found with code").toKoskiHttpStatus
      case Some(row) if !allOids.contains(row.oppijaOid) => OmaDataOAuth2Error(OmaDataOAuth2ErrorType.invalid_request, "No consent found with code").toKoskiHttpStatus
      case Some(row) =>
        oauth2Repository.invalidateBySHA256(codeSHA256, "Consent revoked by resource owner")
        AuditLog.log(KoskiAuditLogMessage(KANSALAINEN_MYDATA_POISTO, session, Map(
          oppijaHenkiloOid -> row.oppijaOid,
          omaDataKumppani -> row.clientId,
          omaDataOAuth2Scope -> row.scope
        )))
        HttpStatus.ok
    }
  }

  def getClientName(clientId: String): LocalizedString = {
    application.koodistoPalvelu.getKoodistoKoodit(application.koodistoPalvelu.getLatestVersionRequired("omadataoauth2client"))
      .find(_.koodiArvo == clientId)
      .flatMap(_.nimi)
      .getOrElse(LocalizedString.unlocalized(clientId))
  }

  def findAktiivisetJaPäättyneetOpinnot(oppijaOid: String, scope: String, overrideSession: KoskiSpecificSession, tokenExpirationTime: String)(kumppaniSession: KoskiSpecificSession): Either[HttpStatus, OmaDataOAuth2AktiivisetJaPäättyneetOpiskeluoikeudet] =
    auditoituKatsominen(OAUTH2_KATSOMINEN_AKTIIVISET_JA_PAATTYNEET_OPINNOT, kumppaniSession, oppijaOid, scope) {
      application.aktiivisetJaPäättyneetOpinnotService.findAktiivisetJaPäättyneetOpinnotOppija(
        oppijaOid,
        merkitseSuoritusjakoTehdyksi = false
      )(overrideSession).map(oppija => {
        OmaDataOAuth2AktiivisetJaPäättyneetOpiskeluoikeudet(
          henkilö = OmaDataOAuth2Henkilötiedot(oppija.henkilö, scope),
          opiskeluoikeudet = oppija.opiskeluoikeudet,
          tokenInfo = OmaDataOAuth2TokenInfo(scope, tokenExpirationTime)
        )
      })
    }

  def findKaikkiTiedot(oppijaOid: String, scope: String, overrideSession: KoskiSpecificSession, tokenExpirationTime: String)(kumppaniSession: KoskiSpecificSession): Either[HttpStatus, OmaDataOAuth2KaikkiOpiskeluoikeudet] =
    auditoituKatsominen(OAUTH2_KATSOMINEN_KAIKKI_TIEDOT, kumppaniSession, oppijaOid, scope) {
      application.oppijaFacade.findOppija(oppijaOid)(overrideSession).flatMap(_.warningsToLeft) match {
        case Right(Oppija(henkilö: TäydellisetHenkilötiedot, opiskeluoikeudet: Seq[Opiskeluoikeus])) =>
          Right(OmaDataOAuth2KaikkiOpiskeluoikeudet(
            henkilö = OmaDataOAuth2Henkilötiedot(henkilö, scope),
            opiskeluoikeudet = opiskeluoikeudet.toList,
            tokenInfo = OmaDataOAuth2TokenInfo(scope, tokenExpirationTime)
          ))
        case Right(_) =>
          Left(KoskiErrorCategory.internalError("Datatype not recognized"))
        case Left(httpStatus) =>
          Left(httpStatus)
      }
    }

  def findKaikkiTiedotJaValintatiedot(oppijaOid: String, scope: String, overrideSession: KoskiSpecificSession, tokenExpirationTime: String)(kumppaniSession: KoskiSpecificSession): Either[HttpStatus, OmaDataOAuth2KaikkiOpiskeluoikeudetJaValintatiedot] =
    auditoituKatsominen(OAUTH2_KATSOMINEN_KAIKKI_TIEDOT_JA_VALINTATIEDOT, kumppaniSession, oppijaOid, scope) {
      application.oppijaFacade.findOppija(oppijaOid, findMasterIfSlaveOid = true)(overrideSession).flatMap(_.warningsToLeft) match {
        case Right(Oppija(henkilö: TäydellisetHenkilötiedot, opiskeluoikeudet: Seq[Opiskeluoikeus])) =>
          try {
            ovaraClient.fetchOpiskelijavalintatiedot(henkilö.oid).map(valintatiedot =>
              OmaDataOAuth2KaikkiOpiskeluoikeudetJaValintatiedot(
                henkilö = OmaDataOAuth2Henkilötiedot(henkilö, scope),
                opiskeluoikeudet = opiskeluoikeudet.toList,
                valintatiedot = convertToOmaDataValintatieto(valintatiedot).filter(_.hakemukset.nonEmpty),
                tokenInfo = OmaDataOAuth2TokenInfo(scope, tokenExpirationTime)
              )
            )
          } catch {
            case NonFatal(e) =>
              logger.error(e)(e.getMessage)
              Left(KoskiErrorCategory.internalError("Valintatietojen käsittelyssä tapahtui odottamaton virhe."))
          }
        case Right(_) =>
          Left(KoskiErrorCategory.internalError("Datatype not recognized"))
        case Left(httpStatus) =>
          Left(httpStatus)
      }
    }

  private def convertToOmaDataValintatieto(valintatiedot: Option[OvaraOpiskelijavalintatieto]): Option[OmaDataOAuth2Valintatieto] =
    valintatiedot.map(application.opiskelijavalintatietoConverter.convert).map { valintatieto =>
      OmaDataOAuth2Valintatieto(
        hakemukset = valintatieto.hakemukset.map { hakemus =>
          OmaDataOAuth2Hakemus(
            hakemusOid = hakemus.hakemusOid,
            haunKohdejoukko = hakemus.haunKohdejoukko,
            hakutapa = hakemus.hakutapa,
            haku = OmaDataOAuth2Haku(oid = hakemus.haku.oid, nimi = hakemus.haku.nimi),
            hakutoiveet = hakemus.hakutoiveet.map { hakutoive =>
              OmaDataOAuth2Hakutoive(
                hakukohde = OmaDataOAuth2HakutoiveOrganisaatio(hakutoive.hakukohde.oid, hakutoive.hakukohde.nimi),
                tarjoaja = hakutoive.tarjoaja.map(t => OmaDataOAuth2HakutoiveOrganisaatio(t.oid, t.nimi)),
                koulutuksenAlkamiskausi = hakutoive.koulutuksenAlkamiskausi,
                koulutuksenAlkamisvuosi = hakutoive.koulutuksenAlkamisvuosi,
                valinnanTila = hakutoive.valinnanTila,
                vastaanotonTila = hakutoive.vastaanotonTila,
                ilmoittautumisenTila = hakutoive.ilmoittautumisenTila,
                johtaaTutkintoon = hakutoive.johtaaTutkintoon
              )
            }
          )
        }
      )
    }
}
