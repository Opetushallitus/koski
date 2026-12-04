package fi.oph.koski.luovutuspalvelu

import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.koskiuser.KoskiSpecificSession

// 403-vastaukset pidetään kumppanikohtaisina, koska ne näkyvät kumppaneille.
sealed abstract class Luovutuspalvelukumppani(
  hasAccessFn: KoskiSpecificSession => Boolean,
  forbiddenFn: () => HttpStatus
) {
  def hasAccess(session: KoskiSpecificSession): Boolean = hasAccessFn(session)
  def forbidden: HttpStatus = forbiddenFn()
}

object Luovutuspalvelukumppani {
  case object Kela extends Luovutuspalvelukumppani(_.hasKelaAccess, () => KoskiErrorCategory.forbidden())
  case object Migri extends Luovutuspalvelukumppani(_.hasMigriAccess, () => KoskiErrorCategory.forbidden())
  case object Valvira extends Luovutuspalvelukumppani(_.hasValviraAccess, () => KoskiErrorCategory.forbidden())
  case object SuomiFi extends Luovutuspalvelukumppani(_.hasSuomiFiAccess, () => KoskiErrorCategory.forbidden())
  case object Sdg extends Luovutuspalvelukumppani(_.hasSdgAccess, () => KoskiErrorCategory.forbidden())
  case object Ytl extends Luovutuspalvelukumppani(_.hasYtlAccess, () => KoskiErrorCategory.forbidden.kiellettyKäyttöoikeus())
  case object Hsl extends Luovutuspalvelukumppani(_.hasHSLAccess, () => KoskiErrorCategory.forbidden.kiellettyKäyttöoikeus())
  // Suostumusperustainen OmaData-luovutus ei ole viranomaisluovutus, mutta käyttää samaa mTLS-tunnistusta ja
  // muiden rajapintojen estoa.
  case object OmaDataOAuth2 extends Luovutuspalvelukumppani(_.hasSomeOmaDataOAuth2Access, () => KoskiErrorCategory.forbidden.vainOmaDataOAuth2())

  val kaikki: List[Luovutuspalvelukumppani] = List(Kela, Migri, Valvira, SuomiFi, Sdg, Ytl, Hsl, OmaDataOAuth2)

  def hasAnyAccess(session: KoskiSpecificSession): Boolean = kaikki.exists(_.hasAccess(session))
}
