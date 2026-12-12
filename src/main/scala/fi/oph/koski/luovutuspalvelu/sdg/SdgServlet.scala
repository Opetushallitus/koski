package fi.oph.koski.luovutuspalvelu.sdg

import fi.oph.koski.config.KoskiApplication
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
    val withOsasuoritukset = params.getAs[Boolean]("osasuoritukset").getOrElse(false)
    val onlyVahvistetut = params.getAs[Boolean]("vainVahvistetut").getOrElse(false)
    val withValintatiedot = params.getAs[Boolean]("valintatiedot").getOrElse(false)

    val queryParams = SdgQueryParams(withOsasuoritukset, onlyVahvistetut, withValintatiedot)

    withJsonBody { json =>
      renderEither(HetuRequest.parse(json).flatMap(application.sdgService.findOppijaByHetu(_, queryParams)(session)))
    }()
  }
}
