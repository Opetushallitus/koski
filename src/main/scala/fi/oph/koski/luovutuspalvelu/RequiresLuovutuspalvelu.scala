package fi.oph.koski.luovutuspalvelu

import fi.oph.koski.koskiuser.{HasKoskiSpecificSession, KoskiSpecificAuthenticationSupport, KoskiSpecificSession}

// Autentikointitapa valitaan sekoittamalla mukaan LuovutuspalveluHeaderAuthenticationSupport (mTLS)
// tai LuovutuspalveluXroadAuthenticationSupport (X-Road).
trait RequiresLuovutuspalvelu extends KoskiSpecificAuthenticationSupport with HasKoskiSpecificSession {
  def kumppani: Luovutuspalvelukumppani

  implicit def session: KoskiSpecificSession = koskiSessionOption.get

  before() {
    getUser match {
      case Left(status) if status.statusCode == 401 =>
        haltWithStatus(status)
      case _ =>
        if (!koskiSessionOption.exists(kumppani.hasAccess)) {
          haltWithStatus(kumppani.forbidden)
        }
    }
  }
}
