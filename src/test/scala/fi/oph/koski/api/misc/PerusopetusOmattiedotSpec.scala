package fi.oph.koski.api.misc

import fi.oph.koski.documentation.ExampleData.{opiskeluoikeusLäsnä, suomenKieli, vahvistusPaikkakunnalla, valtionosuusRahoitteinen}
import fi.oph.koski.documentation.{AhvenanmaanPerusopetusExampleData, ExamplesAikuistenPerusopetus, PerusopetusExampleData}
import fi.oph.koski.documentation.PerusopetusExampleData._
import fi.oph.koski.documentation.YleissivistavakoulutusExampleData.jyväskylänNormaalikoulu
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.schema.{AhvenanmaanPerusopetuksenOpiskeluoikeudenTila, AhvenanmaanPerusopetuksenOpiskeluoikeus, AhvenanmaanPerusopetuksenOpiskeluoikeusjakso, AhvenanmaanPerusopetuksenPäätasonSuoritus, AhvenanmaanPerusopetuksenVastuuJaYhteistyöArviointi, AikuistenPerusopetuksenOpiskeluoikeudenTila, AikuistenPerusopetuksenOpiskeluoikeusjakso, LaajuusVuosiviikkotunneissa, NuortenPerusopetuksenOppiaineenOppimääränSuoritus, NuortenPerusopetuksenOppiaineenSuoritus, OppiaineenTaiToiminta_AlueenSuoritus, PerusopetuksenPäätasonSuoritus}
import fi.oph.koski.{DirtiesFixtures, KoskiHttpSpec}
import org.json4s.jackson.JsonMethods
import org.json4s.{DefaultFormats, JObject}
import org.scalatest.freespec.AnyFreeSpec

import java.time.LocalDate
import java.time.LocalDate.{of => date}

class PerusopetusOmattiedotSpec extends AnyFreeSpec with KoskiHttpSpec with OpiskeluoikeusTestMethodsPerusopetus with DirtiesFixtures {
  implicit val formats: DefaultFormats = DefaultFormats
  val suoritustenLukumäärä = PerusopetusExampleData.kaikkiAineet.get.length

  // Esimerkkiaineiston BI-oppiaineessa on yksilöllistetty oppimäärä, jota ei saa
  // siirtää validaatiot.yksilöllistetynOppimääränViimeinenKäyttöpäivän jälkeen
  // vahvistetulle suoritukselle. Vahvistuspäivä lasketaan alla kuluvasta
  // päivästä, joten ilman lipun poistoa testit alkavat hylätä tallennuksen
  // kyseisen päivämäärän mentyä. Muuhun testattavaan (arvosanojen näkyminen
  // vahvistuksen iän perusteella) lipulla ei ole vaikutusta.
  private def ilmanYksilöllistettyäOppimäärää(
    osasuoritukset: Option[List[OppiaineenTaiToiminta_AlueenSuoritus]]
  ): Option[List[OppiaineenTaiToiminta_AlueenSuoritus]] =
    osasuoritukset.map(_.map {
      case os: NuortenPerusopetuksenOppiaineenSuoritus =>
        os.copy(yksilöllistettyOppimäärä = false)
      case os => os
    })

  private val päättötodistusIlmanYksilöllistämistä = päättötodistusSuoritus.copy(
    osasuoritukset = ilmanYksilöllistettyäOppimäärää(päättötodistusSuoritus.osasuoritukset)
  )

  private val kahdeksannenLuokanSuoritusIlmanYksilöllistämistä = kahdeksannenLuokanSuoritus.copy(
    osasuoritukset = ilmanYksilöllistettyäOppimäärää(kahdeksannenLuokanSuoritus.osasuoritukset)
  )

  "Perusopetuksen oppimäärän suoritus" - {
    "kun suoritus on valmis" - {
      "palautetaan osasuoritukset" in {
        setupOppijaWithOpiskeluoikeus(opiskeluoikeus = defaultOpiskeluoikeus, henkilö = defaultHenkilö.copy(hetu = "251014-5651")) {
          verifyResponseStatusOk()
        }
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
          osasuoritukset.length should equal(suoritustenLukumäärä)
        }
      }
      "palautetaan arvosanat" in {
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
          arvioinnit.length should equal(suoritustenLukumäärä)
        }
      }
    }
    "kun suoritus on kesken" - {
      "ja suoritus ei ole opiskeluoikeuden ainoa päätason suoritus" - {
        "piilotetaan perusopetuksen oppimäärän suoritus" in {
          setupOppijaWithOpiskeluoikeus(opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(päättötodistusSuoritus.copy(vahvistus = None), kahdeksannenLuokanSuoritus)), henkilö = defaultHenkilö.copy(hetu = "251014-5651")) {
            verifyResponseStatusOk()
          }
          get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
            päätasonSuoritukset.length should equal(1)
            (päätasonSuoritukset.head \ "value" \ "classes").extract[List[String]] should not contain "perusopetuksenoppimaaransuoritus"
            osasuoritukset.length should equal(suoritustenLukumäärä)
          }
        }
      }
      "ja suoritus on opiskeluoikeuden ainoa päätason suoritus" - {
        "piilotetaan perusopetuksen oppimäärän osasuoritukset" in {
          setupOppijaWithOpiskeluoikeus(opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(päättötodistusSuoritus.copy(vahvistus = None))), henkilö = defaultHenkilö.copy(hetu = "251014-5651")) {
            verifyResponseStatusOk()
          }
          get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
            päätasonSuoritukset.length should equal(1)
            (päätasonSuoritukset.head \ "value" \ "classes").extract[List[String]] should contain("perusopetuksenoppimaaransuoritus")
            osasuoritukset.length should equal(0)
          }
        }
      }
    }
    "kun suoritus on vahvistettu tänään" - {
      "piilotetaan arvosanat" in {
        val opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(
          yhdeksännenLuokanSuoritus.copy(vahvistus = vahvistus.map(_.copy(päivä = LocalDate.now()))),
          päättötodistusIlmanYksilöllistämistä.copy(vahvistus = vahvistus.map(_.copy(päivä = LocalDate.now())))
        ))
        setupOppijaWithOpiskeluoikeus(opiskeluoikeus = opiskeluoikeus, henkilö = defaultHenkilö.copy(hetu = "251014-5651")) {
          verifyResponseStatusOk()
        }
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
          arvioinnit.length should equal(0)
        }
      }
    }
    "kun suoritus on vahvistettu eilen" - {
      val opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(
        yhdeksännenLuokanSuoritus.copy(vahvistus = vahvistus.map(_.copy(päivä = LocalDate.now().minusDays(1)))),
        päättötodistusIlmanYksilöllistämistä.copy(vahvistus = vahvistus.map(_.copy(päivä = LocalDate.now().minusDays(1))))
      ))
      "palautetaan arvosanat" in {
        setupOppijaWithOpiskeluoikeus(opiskeluoikeus = opiskeluoikeus, henkilö = defaultHenkilö.copy(hetu = "251014-5651")) {
          verifyResponseStatusOk()
        }
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
          arvioinnit.length should equal(suoritustenLukumäärä)
        }
      }
    }
  }
  "Perusopetuksen vuosiluokan suoritus" - {
    "kun suoritus on valmis" - {
      "palautetaan arvosanat" in {
        setupOppijaWithOpiskeluoikeus(opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(kahdeksannenLuokanSuoritus)), henkilö = defaultHenkilö.copy(hetu = "251014-5651")) {
          verifyResponseStatusOk()
        }
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
          arvioinnit.length should equal(suoritustenLukumäärä)
          käyttäytymisenArviointi.length should equal(1)
        }
      }
    }
    "kun suoritus on kesken" - {
      "piilotetaan arvosanat" in {
        setupOppijaWithOpiskeluoikeus(opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(kahdeksannenLuokanSuoritus.copy(vahvistus = None))), henkilö = defaultHenkilö.copy(hetu = "251014-5651")) {
          verifyResponseStatusOk()
        }
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
          arvioinnit.length should equal(0)
          käyttäytymisenArviointi.length should equal(0)
        }
      }
    }
    "kun suoritus on vahvistettu tänään" - {
      "piilotetaan arvosanat" in {
        val opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(kahdeksannenLuokanSuoritusIlmanYksilöllistämistä.copy(vahvistus = vahvistus.map(_.copy(päivä = LocalDate.now())))))
        setupOppijaWithOpiskeluoikeus(opiskeluoikeus = opiskeluoikeus, henkilö = defaultHenkilö.copy(hetu = "251014-5651")) {
          verifyResponseStatusOk()
        }
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
          arvioinnit.length should equal(0)
          käyttäytymisenArviointi.length should equal(0)
        }
      }
    }
    "kun suoritus on vahvistettu eilen" - {
      val opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(kahdeksannenLuokanSuoritusIlmanYksilöllistämistä.copy(vahvistus = vahvistus.map(_.copy(päivä = LocalDate.now().minusDays(1))))))
      "palautetaan arvosanat" in {
        setupOppijaWithOpiskeluoikeus(opiskeluoikeus = opiskeluoikeus, henkilö = defaultHenkilö.copy(hetu = "251014-5651")) {
          verifyResponseStatusOk()
        }
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
          arvioinnit.length should equal(suoritustenLukumäärä)
          käyttäytymisenArviointi.length should equal(1)
        }
      }
    }
  }
  "Perusopetuksen oppiaineen oppimäärän suoritus" - {

    val oppiaineenOppimääränSuoritus =
      NuortenPerusopetuksenOppiaineenOppimääränSuoritus(
        koulutusmoduuli = PerusopetusExampleData.äidinkieli("AI1", diaarinumero = Some(perusopetuksenDiaarinumero)),
        toimipiste = jyväskylänNormaalikoulu,
        arviointi = arviointi(9),
        suoritustapa = suoritustapaErityinenTutkinto,
        vahvistus = vahvistusPaikkakunnalla(),
        suorituskieli = suomenKieli
      )
    "kun suoritus on valmis" - {
      "palautetaan arvosanat" in {
        setupOppijaWithOpiskeluoikeus(opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(oppiaineenOppimääränSuoritus)), henkilö = defaultHenkilö.copy(hetu = "251014-5651")) {
          verifyResponseStatusOk()
        }
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
          arvioinnit.length should equal(1)
        }
      }
    }
    "kun suoritus on kesken" - {
      "piilotetaan arvosanat" in {
        setupOppijaWithOpiskeluoikeus(opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(oppiaineenOppimääränSuoritus.copy(vahvistus = None))), henkilö = defaultHenkilö.copy(hetu = "251014-5651")) {
          verifyResponseStatusOk()
        }
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
          arvioinnit.length should equal(0)
        }
      }
    }
    "kun suoritus on vahvistettu tänään" - {
      "piilotetaan arvosanat" in {
        val opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(oppiaineenOppimääränSuoritus.copy(vahvistus = vahvistus.map(_.copy(päivä = LocalDate.now())))))
        setupOppijaWithOpiskeluoikeus(opiskeluoikeus = opiskeluoikeus, henkilö = defaultHenkilö.copy(hetu = "251014-5651")) {
          verifyResponseStatusOk()
        }
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
          arvioinnit.length should equal(0)
        }
      }
    }
    "kun suoritus on vahvistettu eilen" - {
      val opiskeluoikeus = defaultOpiskeluoikeus.copy(suoritukset = List(oppiaineenOppimääränSuoritus.copy(vahvistus = vahvistus.map(_.copy(päivä = LocalDate.now().minusDays(1))))))
      "palautetaan arvosanat" in {
        setupOppijaWithOpiskeluoikeus(opiskeluoikeus = opiskeluoikeus, henkilö = defaultHenkilö.copy(hetu = "251014-5651")) {
          verifyResponseStatusOk()
        }
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders("251014-5651")) {
          arvioinnit.length should equal(1)
        }
      }
    }
  }

  "Pakollisten oppiainenden laajuuksien piilottaminen" - {
    def verify[A](päätasonSuoritus: PerusopetuksenPäätasonSuoritus, hetu: String)(verifyResponse: => A): A = {
      val pakollinenOppiaine = suoritus(oppiaine("GE").copy(pakollinen = true, laajuus = vuosiviikkotuntia(8))).copy(arviointi = arviointi(9))
      val valinnainenOppiaine = suoritus(oppiaine("LI").copy(pakollinen = false, laajuus = vuosiviikkotuntia(8))).copy(arviointi = arviointi(8))
      val opiskeluoikeus = defaultOpiskeluoikeus.withSuoritukset(List(yhdeksännenLuokanSuoritus, päätasonSuoritus.withOsasuoritukset(Some(List(pakollinenOppiaine, valinnainenOppiaine)))))
      val henkilö = defaultHenkilö.copy(hetu = hetu)

      setupOppijaWithOpiskeluoikeus(opiskeluoikeus, henkilö) {
        verifyResponseStatusOk()
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders(hetu)) {
          verifyResponse
        }
      }
    }
    "nuorten perusopetuksen vuosiluokan suoritus" - {
      "ilman vuosiluokan vahvistusta laajuudet piilotetaan pakollisilta oppiaineilta" in {
        verify(seitsemännenLuokanSuoritus.copy(vahvistus = None), hetu = "090401A8955") {
          laajuudet.length should equal(1)
        }
      }
      "jos vuosiluokan vahvistus on ennen leikkuripäivää, laajuudet piilotetaan pakollisilta oppiaineilta" in {
        verify(seitsemännenLuokanSuoritus.copy(vahvistus = vahvistusPaikkakunnalla(LocalDate.of(2020, 7, 31))), hetu = "090401A8955") {
          laajuudet.length should equal(1)
        }
      }
      "jos vuosiluokka on vahvistettu leikkuripäivänä tai sen jälkeen, kaikki laajuudet näytetään" in {
        verify(seitsemännenLuokanSuoritus.copy(vahvistus = vahvistusPaikkakunnalla(LocalDate.of(2020, 8, 1))), hetu = "090401A8955") {
          laajuudet.length should equal(2)
        }
      }
    }
    "nuorten perusopetuksen oppimäärän suoritus" - {
      "ilman oppimäärän vahvistusta laajuudet piilotetaan pakollisilta oppiaineilta" in {
        verify(päättötodistusSuoritus.copy(vahvistus = None), hetu = "090401A187A") {
          laajuudet.length should equal(0) // Keskeneräisestä oppimäärän suorituksesta piilotetaan kaikki osasuoritukset (suorituksen ollessa ainut)
        }
      }
      "jos vuosiluokan vahvistus on ennen leikkuripäivää, laajuudet piilotetaan pakollisilta oppiaineilta" in {
        verify(päättötodistusSuoritus.copy(vahvistus = vahvistusPaikkakunnalla(LocalDate.of(2020, 7, 31))), hetu = "090401A187A") {
          laajuudet.length should equal(1)
        }
      }
      "jos vuosiluokka on vahvistettu leikkuripäivänä tai sen jälkeen, kaikki laajuudet näytetään" in {
        verify(päättötodistusSuoritus.copy(vahvistus = vahvistusPaikkakunnalla(LocalDate.of(2020, 8, 1))), hetu = "090401A187A") {
          laajuudet.length should equal(2)
        }
      }
    }
  }

  "Aikuisten perusopetuksen oppimäärän suoritus" - {
    "kun suoritus on valmis" - {
      "palautetaan päätason suoritukset, osasuoritukset, arvosanat ja laajuudet" in {
        get("api/omattiedot/editor", headers = kansalainenLoginHeaders(KoskiSpecificMockOppijat.aikuisOpiskelija.hetu.get)) {
          päätasonSuoritukset.length should equal(2)
          osasuoritukset.length should equal(62)
          arvioinnit.length should equal(62)
          laajuudet.length should equal(40)
        }
      }
    }
    "kun suoritus on kesken" - {
      "ja suoritus ei ole opiskeluoikeuden ainoa päätason suoritus" - {
        "näytetään aikuisten perusopetuksen oppimäärän suoritus ilman oppiaineiden arvosanoja keskeneräisiltä suorituksilta sekä laajuuksia pakollisilta oppiaineilta" in {
          setupOppijaWithOpiskeluoikeus(
            opiskeluoikeus = ExamplesAikuistenPerusopetus.aikuistenPerusopetuksenOpiskeluoikeusAlkuvaiheineenValmistunutVanhanOppivelvollisuuslainAikana.copy(
              suoritukset = List(
                ExamplesAikuistenPerusopetus.aikuistenPerusopetuksenAlkuvaiheenSuoritus(),
                ExamplesAikuistenPerusopetus.aikuistenPerusopetukseOppimääränSuoritus(
                  koulutus = ExamplesAikuistenPerusopetus.aikuistenPerusopetus2017,
                  oppiaineet = ExamplesAikuistenPerusopetus.oppiaineidenSuoritukset2017,
                  vahvistus = None
                )
              ),
              tila = AikuistenPerusopetuksenOpiskeluoikeudenTila(
                List(
                  AikuistenPerusopetuksenOpiskeluoikeusjakso(date(2008, 8, 15), opiskeluoikeusLäsnä, Some(valtionosuusRahoitteinen)),
                )
              )
            ),
            henkilö = KoskiSpecificMockOppijat.aikuisOpiskelija
          ) {
            verifyResponseStatusOk()
          }
          get("api/omattiedot/editor", headers = kansalainenLoginHeaders(KoskiSpecificMockOppijat.aikuisOpiskelija.hetu.get)) {
            päätasonSuoritukset.length should equal(2)
            (päätasonSuoritukset.head \ "value" \ "classes").extract[List[String]] should contain("aikuistenperusopetuksenoppimaaransuoritus")
            osasuoritukset.length should equal(62)
            arvioinnit.length should equal(40)
            laajuudet.length should equal(39)
          }
        }
      }
      "ja suoritus on opiskeluoikeuden ainoa päätason suoritus" - {
        "näytetään aikuisten perusopetuksen oppimäärän osasuoritukset ilman oppiaineiden arvosanoja sekä laajuuksia pakollisilta oppiaineilta" in {
          setupOppijaWithOpiskeluoikeus(
            opiskeluoikeus = ExamplesAikuistenPerusopetus.aikuistenPerusopetuksenOpiskeluoikeusAlkuvaiheineenValmistunutVanhanOppivelvollisuuslainAikana.copy(
              suoritukset = List(
                ExamplesAikuistenPerusopetus.aikuistenPerusopetukseOppimääränSuoritus(
                  koulutus = ExamplesAikuistenPerusopetus.aikuistenPerusopetus2017,
                  oppiaineet = ExamplesAikuistenPerusopetus.oppiaineidenSuoritukset2017,
                  vahvistus = None
                )
              ),
              tila = AikuistenPerusopetuksenOpiskeluoikeudenTila(
                List(
                  AikuistenPerusopetuksenOpiskeluoikeusjakso(date(2008, 8, 15), opiskeluoikeusLäsnä, Some(valtionosuusRahoitteinen)),
                )
              )
            ),
            henkilö = KoskiSpecificMockOppijat.aikuisOpiskelija
          ) {
            verifyResponseStatusOk()
          }
          get("api/omattiedot/editor", headers = kansalainenLoginHeaders(KoskiSpecificMockOppijat.aikuisOpiskelija.hetu.get)) {
            päätasonSuoritukset.length should equal(1)
            (päätasonSuoritukset.head \ "value" \ "classes").extract[List[String]] should contain("aikuistenperusopetuksenoppimaaransuoritus")
            osasuoritukset.length should equal(27)
            arvioinnit.length should equal(5)
            laajuudet.length should equal(10)
          }
        }
      }
    }
  }

  "Ahvenanmaan perusopetus" - {
    import AhvenanmaanPerusopetusExampleData.{ahvenanmaanVahvistus, aikuistenPäättötodistuksenSuoritus, päättötodistuksenSuoritus, ysiluokanSuoritus}

    val hetu = "251014-5651"
    val oppiaineidenLukumäärä = päättötodistuksenSuoritus.osasuoritukset.get.length
    val kahdeksannenLuokanSuoritus = AhvenanmaanPerusopetusExampleData.kahdeksannenLuokanSuoritus.copy(
      vastuuJaYhteistyöArvio = Some(AhvenanmaanPerusopetuksenVastuuJaYhteistyöArviointi())
    )
    val vahvistettuTänään = ahvenanmaanVahvistus(LocalDate.now())
    val vahvistettuEilen = ahvenanmaanVahvistus(LocalDate.now().minusDays(1))

    def läsnäolevaOpiskeluoikeus(
      opiskeluoikeus: AhvenanmaanPerusopetuksenOpiskeluoikeus,
      suoritukset: List[AhvenanmaanPerusopetuksenPäätasonSuoritus]
    ) = opiskeluoikeus.copy(
      tila = AhvenanmaanPerusopetuksenOpiskeluoikeudenTila(List(
        AhvenanmaanPerusopetuksenOpiskeluoikeusjakso(opiskeluoikeus.alkamispäivä.get, opiskeluoikeusLäsnä)
      )),
      suoritukset = suoritukset
    )

    def nuorten(suoritukset: AhvenanmaanPerusopetuksenPäätasonSuoritus*) =
      läsnäolevaOpiskeluoikeus(AhvenanmaanPerusopetusExampleData.opiskeluoikeus, suoritukset.toList)

    def aikuisten(suoritukset: AhvenanmaanPerusopetuksenPäätasonSuoritus*) =
      läsnäolevaOpiskeluoikeus(AhvenanmaanPerusopetusExampleData.aikuistenOpiskeluoikeus, suoritukset.toList)

    def omatTiedot[A](opiskeluoikeus: AhvenanmaanPerusopetuksenOpiskeluoikeus)(verifyResponse: => A): A = {
      setupOppijaWithOpiskeluoikeus(opiskeluoikeus, henkilö = defaultHenkilö.copy(hetu = hetu)) {
        verifyResponseStatusOk()
      }
      get("api/omattiedot/editor", headers = kansalainenLoginHeaders(hetu)) {
        verifyResponse
      }
    }

    def oppimääränSuoritusNäkyy = päätasonSuoritukset.exists(s =>
      (s \ "value" \ "classes").extract[List[String]].contains("ahvenanmaanperusopetuksenoppimaaransuoritus")
    )

    "Vuosiluokan suoritus" - {
      "kun suoritus on kesken, piilotetaan arvosanat ja vastuu ja yhteistyö -arvio" in {
        omatTiedot(nuorten(kahdeksannenLuokanSuoritus.copy(vahvistus = None))) {
          osasuoritukset.length should equal(oppiaineidenLukumäärä)
          arvioinnit.length should equal(0)
          vastuuJaYhteistyöArvio.length should equal(0)
        }
      }
      "kun suoritus on vahvistettu tänään, piilotetaan arvosanat ja vastuu ja yhteistyö -arvio" in {
        omatTiedot(nuorten(kahdeksannenLuokanSuoritus.copy(vahvistus = vahvistettuTänään))) {
          arvioinnit.length should equal(0)
          vastuuJaYhteistyöArvio.length should equal(0)
        }
      }
      "kun suoritus on vahvistettu eilen, palautetaan arvosanat ja vastuu ja yhteistyö -arvio" in {
        omatTiedot(nuorten(kahdeksannenLuokanSuoritus.copy(vahvistus = vahvistettuEilen))) {
          arvioinnit.length should equal(oppiaineidenLukumäärä)
          vastuuJaYhteistyöArvio.length should equal(1)
        }
      }
    }

    "Oppimäärän suoritus" - {
      "kun suoritus on kesken" - {
        "ja suoritus ei ole opiskeluoikeuden ainoa päätason suoritus, piilotetaan oppimäärän suoritus" in {
          omatTiedot(nuorten(kahdeksannenLuokanSuoritus, päättötodistuksenSuoritus.copy(vahvistus = None))) {
            päätasonSuoritukset.length should equal(1)
            oppimääränSuoritusNäkyy should be(false)
            arvioinnit.length should equal(oppiaineidenLukumäärä)
          }
        }
        "ja suoritus on opiskeluoikeuden ainoa päätason suoritus, piilotetaan osasuoritukset" in {
          omatTiedot(nuorten(päättötodistuksenSuoritus.copy(vahvistus = None))) {
            päätasonSuoritukset.length should equal(1)
            oppimääränSuoritusNäkyy should be(true)
            osasuoritukset.length should equal(0)
          }
        }
      }
      "kun suoritus on vahvistettu tänään, piilotetaan arvosanat" in {
        omatTiedot(nuorten(ysiluokanSuoritus.copy(vahvistus = vahvistettuTänään), päättötodistuksenSuoritus.copy(vahvistus = vahvistettuTänään))) {
          osasuoritukset.length should equal(oppiaineidenLukumäärä)
          arvioinnit.length should equal(0)
        }
      }
      "kun suoritus on vahvistettu eilen, palautetaan arvosanat" in {
        omatTiedot(nuorten(ysiluokanSuoritus.copy(vahvistus = vahvistettuEilen), päättötodistuksenSuoritus.copy(vahvistus = vahvistettuEilen))) {
          arvioinnit.length should equal(oppiaineidenLukumäärä)
        }
      }
    }

    "Oppimäärän suoritus (muut kuin oppivelvolliset)" - {
      "kun suoritus on kesken, palautetaan osasuoritukset ilman arvosanoja" in {
        omatTiedot(aikuisten(aikuistenPäättötodistuksenSuoritus.copy(vahvistus = None))) {
          päätasonSuoritukset.length should equal(1)
          osasuoritukset.length should equal(oppiaineidenLukumäärä)
          arvioinnit.length should equal(0)
        }
      }
      "kun suoritus on vahvistettu tänään, piilotetaan arvosanat" in {
        omatTiedot(aikuisten(aikuistenPäättötodistuksenSuoritus.copy(vahvistus = vahvistettuTänään))) {
          arvioinnit.length should equal(0)
        }
      }
      "kun suoritus on vahvistettu eilen, palautetaan arvosanat" in {
        omatTiedot(aikuisten(aikuistenPäättötodistuksenSuoritus.copy(vahvistus = vahvistettuEilen))) {
          arvioinnit.length should equal(oppiaineidenLukumäärä)
        }
      }
    }
  }

  "Ahvenanmaan perusopetuksen pakollisten oppiaineiden laajuuksien piilottaminen" - {
    import AhvenanmaanPerusopetusExampleData.{ahvenanmaanVahvistus, aikuistenOpiskeluoikeus, aikuistenPäättötodistuksenSuoritus, kahdeksannenLuokanSuoritus, oppiaine, oppiaineenSuoritus, opiskeluoikeus, vierasKieli}

    val hetu = "251014-5651"
    val laajuudellisetOppiaineet = Some(List(
      oppiaineenSuoritus(oppiaine("SV", "Svenska").copy(laajuus = Some(LaajuusVuosiviikkotunneissa(3))), 9),
      oppiaineenSuoritus(vierasKieli("B1", "FI").copy(pakollinen = false, laajuus = Some(LaajuusVuosiviikkotunneissa(2))), 7)
    ))

    def verify[A](oo: AhvenanmaanPerusopetuksenOpiskeluoikeus, suoritus: AhvenanmaanPerusopetuksenPäätasonSuoritus)(verifyResponse: => A): A = {
      val läsnä = oo.copy(
        tila = AhvenanmaanPerusopetuksenOpiskeluoikeudenTila(List(
          AhvenanmaanPerusopetuksenOpiskeluoikeusjakso(oo.alkamispäivä.get, opiskeluoikeusLäsnä)
        )),
        suoritukset = List(suoritus)
      )
      setupOppijaWithOpiskeluoikeus(läsnä, henkilö = defaultHenkilö.copy(hetu = hetu)) {
        verifyResponseStatusOk()
      }
      get("api/omattiedot/editor", headers = kansalainenLoginHeaders(hetu)) {
        verifyResponse
      }
    }

    "vuosiluokan suoritus" - {
      "ilman vahvistusta laajuudet piilotetaan pakollisilta oppiaineilta" in {
        verify(opiskeluoikeus, kahdeksannenLuokanSuoritus.copy(vahvistus = None, osasuoritukset = laajuudellisetOppiaineet)) {
          laajuudet.length should equal(1)
        }
      }
      "vahvistetulta suoritukselta näytetään kaikki laajuudet" in {
        verify(opiskeluoikeus, kahdeksannenLuokanSuoritus.copy(vahvistus = ahvenanmaanVahvistus(LocalDate.now().minusDays(1)), osasuoritukset = laajuudellisetOppiaineet)) {
          laajuudet.length should equal(2)
        }
      }
    }
    "oppimäärän suoritus (muut kuin oppivelvolliset)" - {
      "ilman vahvistusta laajuudet piilotetaan pakollisilta oppiaineilta" in {
        verify(aikuistenOpiskeluoikeus, aikuistenPäättötodistuksenSuoritus.copy(vahvistus = None, osasuoritukset = laajuudellisetOppiaineet)) {
          laajuudet.length should equal(1)
        }
      }
      "vahvistetulta suoritukselta näytetään kaikki laajuudet" in {
        verify(aikuistenOpiskeluoikeus, aikuistenPäättötodistuksenSuoritus.copy(vahvistus = ahvenanmaanVahvistus(LocalDate.now().minusDays(1)), osasuoritukset = laajuudellisetOppiaineet)) {
          laajuudet.length should equal(2)
        }
      }
    }
  }

  def vastuuJaYhteistyöArvio = JsonMethods.parse(body).filter { json =>
    (json \ "key").extractOpt[String].contains("vastuuJaYhteistyöArvio") && (json \ "model" \ "value").toOption.isDefined
  }

  def käyttäytymisenArviointi = JsonMethods.parse(body).filter { json =>
    (json \ "key").extractOpt[String].contains("käyttäytymisenArvio") && (json \ "model" \ "value").toOption.isDefined
  }

  def arvioinnit = JsonMethods.parse(body).filter { json =>
    (json \ "key").extractOpt[String].contains("arviointi") && (json \ "model" \ "value").toOption.isDefined
  }

  def laajuudet = JsonMethods.parse(body).filter { json =>
    (json \ "key").extractOpt[String].contains("laajuus") && (json \ "model" \ "value").toOption.isDefined
  }

  def päätasonSuoritukset = JsonMethods.parse(body)
    .filter(json => (json \ "key").extractOpt[String].contains("suoritukset") && (json \ "model" \ "value").toOption.isDefined)
    .map(json => json \ "model" \ "value")
    .flatMap(json => json.extract[List[JObject]])

  def osasuoritukset = päätasonSuoritukset.flatMap(suoritusJson =>
    suoritusJson
      .filter(json => (json \ "key").extractOpt[String].contains("osasuoritukset"))
      .map(json => json \ "model" \ "value")
      .flatMap(json => json.extract[List[JObject]])
  )
}
