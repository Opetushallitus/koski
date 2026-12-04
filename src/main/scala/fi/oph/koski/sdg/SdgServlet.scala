package fi.oph.koski.sdg

import fi.oph.koski.config.KoskiApplication
import fi.oph.koski.koskiuser.KoskiSpecificSession
import fi.oph.koski.log.{AuditLog, KoskiAuditLogMessage, KoskiAuditLogMessageField, KoskiOperation}
import fi.oph.koski.luovutuspalvelu.{HetuRequest, Luovutuspalvelukumppani, LuovutuspalveluHeaderAuthenticationSupport, RequiresLuovutuspalvelu}
import fi.oph.koski.servlet.{KoskiSpecificApiServlet, NoCache}

case class SdgQueryParams(
  withOsasuoritukset: Boolean = false,
  onlyVahvistetut: Boolean = false,
  withValintatiedot: Boolean = false
)

class SdgServlet(implicit val application: KoskiApplication) extends KoskiSpecificApiServlet with RequiresLuovutuspalvelu with LuovutuspalveluHeaderAuthenticationSupport with NoCache {
  val kumppani: Luovutuspalvelukumppani = Luovutuspalvelukumppani.Sdg

  post("/hetu") {
    val ophKatselijaUser = KoskiSpecificSession.ophKatselijaUser(request)

    val withOsasuoritukset = params.getAs[Boolean]("osasuoritukset").getOrElse(false)
    val onlyVahvistetut = params.getAs[Boolean]("vainVahvistetut").getOrElse(false)
    val withValintatiedot = params.getAs[Boolean]("valintatiedot").getOrElse(false)

    val queryParams = SdgQueryParams(withOsasuoritukset, onlyVahvistetut, withValintatiedot)

    withJsonBody { json =>
      val result = for {
        hetu <- HetuRequest.parse(json)
        oppija <- application.sdgService.findOppijaByHetu(hetu, queryParams)(ophKatselijaUser)
      } yield {
        logOppijaAccess(oppija.henkilö.oid)
        oppija
      }

      renderEither(result)
    }()
  }

  private def logOppijaAccess(oppijaOid: String)(implicit user: KoskiSpecificSession): Unit =
    AuditLog
      .log(
        KoskiAuditLogMessage(
          KoskiOperation.SDG_OPISKELUOIKEUS_HAKU,
          user,
          Map(
            KoskiAuditLogMessageField.oppijaHenkiloOid -> oppijaOid,
          )
        )
      )
}
