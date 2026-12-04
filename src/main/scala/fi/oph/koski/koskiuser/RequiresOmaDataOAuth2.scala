package fi.oph.koski.koskiuser

import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.luovutuspalvelu.KoskiLuovutuspalveluHeaderAuthenticationSupport

trait RequiresOmaDataOAuth2 extends KoskiLuovutuspalveluHeaderAuthenticationSupport {
  implicit def koskiSession: KoskiSpecificSession = koskiSessionOption.get

  before() {
    getUser match {
      case Left(status) if status.statusCode == 401 =>
        haltWithStatus(status)
      case _ =>
        if (!koskiSessionOption.exists(_.hasSomeOmaDataOAuth2Access)) {
          haltWithStatus(KoskiErrorCategory.forbidden.vainOmaDataOAuth2())
        }
    }
  }
}
