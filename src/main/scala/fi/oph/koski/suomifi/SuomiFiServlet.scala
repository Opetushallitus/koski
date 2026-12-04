package fi.oph.koski.suomifi

import fi.oph.koski.config.KoskiApplication
import fi.oph.koski.luovutuspalvelu.{HetuRequest, Luovutuspalvelukumppani, LuovutuspalveluHeaderAuthenticationSupport, RequiresLuovutuspalvelu}
import fi.oph.koski.servlet.{KoskiSpecificApiServlet, NoCache}

class SuomiFiServlet(implicit val application: KoskiApplication) extends KoskiSpecificApiServlet with RequiresLuovutuspalvelu with LuovutuspalveluHeaderAuthenticationSupport with NoCache {
  val kumppani: Luovutuspalvelukumppani = Luovutuspalvelukumppani.SuomiFi

  private val suomiFiService = new SuomiFiService(application)

  post("/rekisteritiedot") {
    withJsonBody { json =>
      renderEither(
        HetuRequest.parse(json)
          .flatMap(hetu => application.hetu.validate(hetu))
          .flatMap(hetu => suomiFiService.suomiFiOpiskeluoikeudet(hetu))
      )
    }()
  }
}
