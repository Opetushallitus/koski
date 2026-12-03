package fi.oph.koski.documentation

import java.time.LocalDate
import java.time.LocalDate.{of => date}

import fi.oph.koski.documentation.ExampleData._
import fi.oph.koski.documentation.YleissivistavakoulutusExampleData.oppilaitos
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.henkilo.MockOppijat.asUusiOppija
import fi.oph.koski.localization.LocalizedStringImplicits._
import fi.oph.koski.organisaatio.MockOrganisaatiot
import fi.oph.koski.schema._

object AhvenanmaanAmmatillinenExampleData {
  lazy val ålandsYrkesgymnasium: Oppilaitos = oppilaitos(MockOrganisaatiot.ålandsYrkesgymnasium)
  lazy val ålandsYrkesgymnasiumToimipiste: OidOrganisaatio = OidOrganisaatio(MockOrganisaatiot.ålandsYrkesgymnasium)
  val maarianhamina = Koodistokoodiviite(koodistoUri = "kunta", koodiarvo = "478", nimi = Some(Finnish("Maarianhamina")))

  // Ålands yrkesgymnasium käyttää manner-Suomen perusteita; ajoneuvoalan perustutkinnon peruste OPH-5410-2021 on
  // myös ePerusteiden mockidatassa.
  val ajoneuvoalanPerustutkinto = AmmatillinenTutkintoKoulutus(Koodistokoodiviite("351301", "koulutus"), perusteenDiaarinumero = Some("OPH-5410-2021"))

  def arviointi(arvosana: String, päivä: LocalDate) =
    Some(List(AmmatillinenArviointi(Koodistokoodiviite(arvosana, "arviointiasteikkoammatillinen15"), päivä)))

  private val ammatillisetTutkinnonOsat = Some(Koodistokoodiviite("1", "ammatillisentutkinnonosanryhma"))
  private val yhteisetTutkinnonOsat = Some(Koodistokoodiviite("2", "ammatillisentutkinnonosanryhma"))

  private def tutkinnonOsa(koodi: String, pakollinen: Boolean, laajuus: Double, arvosana: String, päivä: LocalDate) =
    MuunAmmatillisenTutkinnonOsanSuoritus(
      koulutusmoduuli = MuuValtakunnallinenTutkinnonOsa(Koodistokoodiviite(koodi, "tutkinnonosat"), pakollinen, Some(LaajuusOsaamispisteissä(laajuus))),
      tutkinnonOsanRyhmä = ammatillisetTutkinnonOsat,
      toimipiste = Some(ålandsYrkesgymnasiumToimipiste),
      arviointi = arviointi(arvosana, päivä)
    )

  private def yhteinenTutkinnonOsa(koodi: String, arvosana: String, päivä: LocalDate, osaAlueet: List[AmmatillisenTutkinnonOsanOsaAlue]) =
    YhteisenAmmatillisenTutkinnonOsanSuoritus(
      koulutusmoduuli = YhteinenTutkinnonOsa(Koodistokoodiviite(koodi, "tutkinnonosat"), pakollinen = true, Some(LaajuusOsaamispisteissä(osaAlueet.flatMap(_.laajuus).map(_.arvo).sum))),
      tutkinnonOsanRyhmä = yhteisetTutkinnonOsat,
      toimipiste = Some(ålandsYrkesgymnasiumToimipiste),
      arviointi = arviointi(arvosana, päivä),
      osasuoritukset = Some(osaAlueet.map(osaAlue => YhteisenTutkinnonOsanOsaAlueenSuoritus(koulutusmoduuli = osaAlue, arviointi = arviointi(arvosana, päivä))))
    )

  private def osaAlue(koodi: String, pakollinen: Boolean, laajuus: Double) =
    ValtakunnallinenAmmatillisenTutkinnonOsanOsaAlue(Koodistokoodiviite(koodi, "ammatillisenoppiaineet"), pakollinen, Some(LaajuusOsaamispisteissä(laajuus)))

  private def kielivalinnallinenOsaAlue(koodi: String, kieli: String, pakollinen: Boolean, laajuus: Double) =
    AmmatillisenTutkinnonViestintäJaVuorovaikutusKielivalinnalla(Koodistokoodiviite(koodi, "ammatillisenoppiaineet"), Koodistokoodiviite(kieli, "kielivalikoima"), pakollinen, Some(LaajuusOsaamispisteissä(laajuus)))

  val ajoneuvonHuoltotyöt = tutkinnonOsa("106945", pakollinen = true, 25, "4", date(2025, 5, 20)).copy(
    näyttö = Some(Näyttö(
      kuvaus = Some("Årsservice av personbil"),
      suorituspaikka = Some(NäytönSuorituspaikka(Koodistokoodiviite("1", "ammatillisennaytonsuorituspaikka"), "Bilverkstaden i Mariehamn")),
      suoritusaika = Some(NäytönSuoritusaika(date(2025, 5, 5), date(2025, 5, 9))),
      arviointi = None
    ))
  )

  val ruiskumaalaustyöt = tutkinnonOsa("106943", pakollinen = false, 30, "3", date(2025, 11, 14))

  val viestintäJaVuorovaikutusosaaminen = yhteinenTutkinnonOsa("106727", "4", date(2026, 4, 17), List(
    kielivalinnallinenOsaAlue("VVAI22", "SV", pakollinen = true, 4),
    kielivalinnallinenOsaAlue("VVAI22", "SV", pakollinen = false, 3),
    kielivalinnallinenOsaAlue("VVVK", "EN", pakollinen = true, 3),
    kielivalinnallinenOsaAlue("VVVK", "EN", pakollinen = false, 3),
    osaAlue("VVTD", pakollinen = true, 2),
    osaAlue("VVTL", pakollinen = true, 1)
  ))

  val matemaattisLuonnontieteellinenOsaaminen = yhteinenTutkinnonOsa("106728", "3", date(2025, 12, 12), List(
    osaAlue("MLMA", pakollinen = true, 4),
    osaAlue("MLMA", pakollinen = false, 3),
    osaAlue("MLFK", pakollinen = true, 2)
  ))

  val yhteiskuntaJaTyöelämäosaaminen = yhteinenTutkinnonOsa("106729", "4", date(2026, 3, 6), List(
    osaAlue("YTYK", pakollinen = true, 2),
    osaAlue("YTTT", pakollinen = true, 2),
    osaAlue("YTOU", pakollinen = true, 1),
    osaAlue("YTYY", pakollinen = true, 1),
    osaAlue("YTTH", pakollinen = true, 2),
    osaAlue("YTTH", pakollinen = false, 3),
    osaAlue("YTKK", pakollinen = true, 1)
  ))

  val perustutkinnonSuoritus = AhvenanmaanAmmatillisenTutkinnonSuoritus(
    koulutusmoduuli = ajoneuvoalanPerustutkinto,
    toimipiste = ålandsYrkesgymnasiumToimipiste,
    alkamispäivä = Some(date(2023, 8, 15)),
    vahvistus = vahvistus(date(2026, 5, 29), ålandsYrkesgymnasium, Some(maarianhamina)),
    suorituskieli = ruotsinKieli,
    keskiarvo = Some(3.6),
    osasuoritukset = Some(List(
      ajoneuvonHuoltotyöt,
      ruiskumaalaustyöt,
      viestintäJaVuorovaikutusosaaminen,
      matemaattisLuonnontieteellinenOsaaminen,
      yhteiskuntaJaTyöelämäosaaminen
    ))
  )

  val opiskeluoikeus = AhvenanmaanAmmatillinenOpiskeluoikeus(
    oppilaitos = Some(ålandsYrkesgymnasium),
    tila = AhvenanmaanAmmatillinenOpiskeluoikeudenTila(List(
      AhvenanmaanAmmatillinenOpiskeluoikeusjakso(date(2023, 8, 15), opiskeluoikeusLäsnä),
      AhvenanmaanAmmatillinenOpiskeluoikeusjakso(date(2026, 5, 29), opiskeluoikeusValmistunut)
    )),
    suoritukset = List(perustutkinnonSuoritus)
  )
}

object ExamplesAhvenanmaanAmmatillinen {
  import AhvenanmaanAmmatillinenExampleData._

  val ahvenanmaanAmmattiopiskelija = Oppija(
    asUusiOppija(KoskiSpecificMockOppijat.ahvenanmaanAmmattiopiskelija),
    List(opiskeluoikeus)
  )

  val examples = List(
    Example("ahvenanmaan ammatillinen - perustutkinto", "Ahvenanmaalainen opiskelija on suorittanut ammatillisen perustutkinnon (grundexamen)", ahvenanmaanAmmattiopiskelija),
  )
}
