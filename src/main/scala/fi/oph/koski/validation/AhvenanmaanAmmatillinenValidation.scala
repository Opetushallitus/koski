package fi.oph.koski.validation

import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.schema._

// Vain Ahvenanmaan ammatillista koulutusta koskevat säännöt. Manner-Suomen säännöt koskevat sitä
// MannerSuomenTaiAhvenanmaan*-traittien kautta (ks. Ammatillinen.scala).
object AhvenanmaanAmmatillinenValidation {
  def validateOpiskeluoikeus(opiskeluoikeus: KoskeenTallennettavaOpiskeluoikeus): HttpStatus = opiskeluoikeus match {
    case oo: AhvenanmaanAmmatillinenOpiskeluoikeus => validateEiRahoituksenPiirissä(oo)
    case _ => HttpStatus.ok
  }

  // Tieto liittyy manner-Suomen rahoitukseen, jonka piiriin Ahvenanmaan koulutus ei kuulu; siksi myöskään
  // opiskeluoikeusjaksoilla ei ole opintojenRahoitus-kenttää.
  private def validateEiRahoituksenPiirissä(oo: AhvenanmaanAmmatillinenOpiskeluoikeus): HttpStatus = {
    val rahoituksenPiirissä = oo.suoritukset.flatMap(_.rekursiivisetOsasuoritukset).exists {
      case s: MahdollisestiTunnustettu => s.tunnustettuRahoituksenPiirissä
      case _ => false
    }
    HttpStatus.validate(!rahoituksenPiirissä)(KoskiErrorCategory.badRequest.validation.ammatillinen.rahoituksenPiirissäAhvenanmaalla())
  }
}
