package fi.oph.koski.validation

import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.raportit.AhvenanmaanKunnat
import fi.oph.koski.schema._

// Kotipaikka on ainoa organisaatiodatasta löytyvä tunnusmerkki ahvenanmaalaiselle oppilaitokselle,
// ks. OppilaitosServlet, joka tarjoaa tyyppejä luontidialogissa samalla perusteella.
object AhvenanmaanOppilaitosValidation {
  def validateOpiskeluoikeus(oo: KoskeenTallennettavaOpiskeluoikeus): HttpStatus = {
    val ahvenanmaalainenOppilaitos = oo.oppilaitos.exists(AhvenanmaanKunnat.onAhvenanmaalainenKunta)
    oo.tyyppi.koodiarvo match {
      case tyyppi if ahvenanmaanTyypit.contains(tyyppi) =>
        HttpStatus.validate(ahvenanmaalainenOppilaitos)(
          KoskiErrorCategory.badRequest.validation.organisaatio.eiAhvenanmaalainenOppilaitos()
        )
      case tyyppi if korvattavatMannerSuomenTyypit.contains(tyyppi) =>
        HttpStatus.validate(!ahvenanmaalainenOppilaitos)(
          KoskiErrorCategory.badRequest.validation.organisaatio.ahvenanmaalainenOppilaitos()
        )
      case _ => HttpStatus.ok
    }
  }

  private val ahvenanmaanTyypit = Set(
    OpiskeluoikeudenTyyppi.ahvenanmaanperusopetus,
    OpiskeluoikeudenTyyppi.ahvenanmaanammatillinenkoulutus
  ).map(_.koodiarvo)

  // Samat tyypit, jotka OppilaitosServlet korvaa luontidialogissa Ahvenanmaan tyypeillä.
  // Perusopetukseen valmistava opetus jää sallituksi, koska dialogi tarjoaa sitä esiopetuksen rinnalla.
  private val korvattavatMannerSuomenTyypit = Set(
    OpiskeluoikeudenTyyppi.perusopetus,
    OpiskeluoikeudenTyyppi.perusopetuksenlisaopetus,
    OpiskeluoikeudenTyyppi.aikuistenperusopetus,
    OpiskeluoikeudenTyyppi.ammatillinenkoulutus
  ).map(_.koodiarvo)
}
