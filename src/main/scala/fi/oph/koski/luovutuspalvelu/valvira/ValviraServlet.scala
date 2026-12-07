package fi.oph.koski.luovutuspalvelu.valvira

import fi.oph.koski.config.KoskiApplication
import fi.oph.koski.luovutuspalvelu.{Luovutuspalvelukumppani, LuovutuspalveluHeaderAuthenticationSupport, RequiresLuovutuspalvelu}
import fi.oph.koski.servlet.{KoskiSpecificApiServlet, NoCache}

class ValviraServlet(implicit val application: KoskiApplication) extends KoskiSpecificApiServlet with NoCache with RequiresLuovutuspalvelu with LuovutuspalveluHeaderAuthenticationSupport {
  val kumppani: Luovutuspalvelukumppani = Luovutuspalvelukumppani.Valvira

  get("/:hetu") {
    renderEither(application.valviraService.getOppijaByHetu(params("hetu")))
  }
}
