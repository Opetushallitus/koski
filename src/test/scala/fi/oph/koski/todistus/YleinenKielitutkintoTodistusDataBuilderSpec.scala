package fi.oph.koski.todistus

import fi.oph.koski.KoskiApplicationForTests
import fi.oph.koski.documentation.ExamplesKielitutkinto.YleisetKielitutkinnot
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.localization.{MockLocalizationRepository, UpdateLocalization}
import fi.oph.koski.opiskeluoikeus.OidGenerator
import fi.oph.koski.organisaatio.MockOrganisaatiot.YleinenKielitutkintoOrg
import fi.oph.koski.organisaatio.MockOrganisaatiot
import fi.oph.koski.schema.KoskiSchema.strictDeserialization
import fi.oph.koski.schema._
import fi.oph.koski.todistus.yleinenkielitutkinto.{YleinenKielitutkintoTodistusData, YleinenKielitutkintoTodistusDataBuilder}
import org.json4s.jackson.JsonMethods
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

import java.time.LocalDate

class YleinenKielitutkintoTodistusDataBuilderSpec extends AnyFreeSpec with Matchers {
  private val app = KoskiApplicationForTests
  private val generator = new YleinenKielitutkintoTodistusDataBuilder(app)
  private val mockOppija = KoskiSpecificMockOppijat.kielitutkinnonSuorittaja

  private val oidGenerator = OidGenerator(app.config)
  private val localizationRepository = app.koskiLocalizationRepository.asInstanceOf[MockLocalizationRepository]

  "YleinenKielitutkintoTodistusDataBuilder" - {
    "Osasuoritusten järjestäminen" - {
      "järjestää osasuoritukset oikeaan järjestykseen" in {
        val osasuoritukset = List(
          createOsakokeenSuoritus("puhuminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("tekstinymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puheenymmartaminen", "4", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("kirjoittaminen", "alle3", LocalDate.of(2011, 3, 4))
        )

        val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
        val todistusJob = createTodistusJob()

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) => fail(s"Virhe todistuksen luonnissa: ${error.errorString.mkString(", ")}")
          case Right(_) => // OK
        }
        val todistusData = result.toOption.get.asInstanceOf[YleinenKielitutkintoTodistusData]

        // Oikea järjestys: puheenymmartaminen, puhuminen, tekstinymmartaminen, kirjoittaminen
        todistusData.suorituksetJaArvosanat.map(_.suoritus) should equal(List(
          "Puheen ymmärtäminen",
          "Puhuminen",
          "Tekstin ymmärtäminen",
          "Kirjoittaminen"
        ))
      }
    }

    "Arvioinnin valinta" - {
      "valitsee tuoreimman arvioinnin, kun osasuorituksella on useita arviointeja" in {
        val osasuoritukset = List(
          createOsakokeenSuoritusMultipleArvioinnit(
            "tekstinymmartaminen",
            List(
              ("2", LocalDate.of(2011, 1, 15)), // Vanhempi arviointi
              ("4", LocalDate.of(2011, 3, 4))   // Uudempi arviointi
            )
          ),
          createOsakokeenSuoritus("kirjoittaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puheenymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puhuminen", "3", LocalDate.of(2011, 3, 4))
        )

        val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
        val todistusJob = createTodistusJob()

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) => fail(s"Virhe todistuksen luonnissa: ${error.errorString.mkString(", ")}")
          case Right(_) => // OK
        }
        val todistusData = result.toOption.get.asInstanceOf[YleinenKielitutkintoTodistusData]

        // Tekstinymmärtämisen arvosanan pitäisi olla "4" (uudempi), ei "2" (vanhempi)
        val tekstinymmartaminenSuoritus = todistusData.suorituksetJaArvosanat
          .find(_.suoritus == "Tekstin ymmärtäminen")

        tekstinymmartaminenSuoritus should not be empty
        tekstinymmartaminenSuoritus.get.arvosana should equal("4")
      }

      "valitsee tuoreimman arvioinnin oikein, kun arviointipäivät ovat käänteisessä järjestyksessä" in {
        val osasuoritukset = List(
          createOsakokeenSuoritusMultipleArvioinnit(
            "tekstinymmartaminen",
            List(
              ("5", LocalDate.of(2011, 3, 4)),   // Uudempi arviointi ensin
              ("2", LocalDate.of(2011, 1, 15))   // Vanhempi arviointi
            )
          ),
          createOsakokeenSuoritus("kirjoittaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puheenymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puhuminen", "3", LocalDate.of(2011, 3, 4))
        )

        val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
        val todistusJob = createTodistusJob()

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) => fail(s"Virhe todistuksen luonnissa: ${error.errorString.mkString(", ")}")
          case Right(_) => // OK
        }
        val todistusData = result.toOption.get.asInstanceOf[YleinenKielitutkintoTodistusData]

        val tekstinymmartaminenSuoritus = todistusData.suorituksetJaArvosanat
          .find(_.suoritus == "Tekstin ymmärtäminen")

        tekstinymmartaminenSuoritus should not be empty
        tekstinymmartaminenSuoritus.get.arvosana should equal("5")
      }

      "valitsee tuoreimman arvioinnin kolmesta vaihtoehdosta" in {
        val osasuoritukset = List(
          createOsakokeenSuoritusMultipleArvioinnit(
            "tekstinymmartaminen",
            List(
              ("2", LocalDate.of(2011, 1, 15)),  // Vanhin
              ("3", LocalDate.of(2011, 2, 10)),  // Keskimmäinen
              ("5", LocalDate.of(2011, 3, 4))    // Tuorein
            )
          ),
          createOsakokeenSuoritus("kirjoittaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puheenymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puhuminen", "3", LocalDate.of(2011, 3, 4))
        )

        val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
        val todistusJob = createTodistusJob()

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) => fail(s"Virhe todistuksen luonnissa: ${error.errorString.mkString(", ")}")
          case Right(_) => // OK
        }
        val todistusData = result.toOption.get.asInstanceOf[YleinenKielitutkintoTodistusData]

        val tekstinymmartaminenSuoritus = todistusData.suorituksetJaArvosanat
          .find(_.suoritus == "Tekstin ymmärtäminen")

        tekstinymmartaminenSuoritus should not be empty
        tekstinymmartaminenSuoritus.get.arvosana should equal("5")
      }
    }

    "Osasuoritusten määrän validointi" - {
      "hyväksyy todistuksen, kun osasuorituksia on tasan 4" in {
        val osasuoritukset = List(
          createOsakokeenSuoritus("puheenymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puhuminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("tekstinymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("kirjoittaminen", "3", LocalDate.of(2011, 3, 4))
        )

        val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
        val todistusJob = createTodistusJob()

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) => fail(s"Virhe todistuksen luonnissa: ${error.errorString.mkString(", ")}")
          case Right(_) => // OK, testi läpi
        }
      }

      "hylkää todistuksen, kun osasuorituksia on liian vähän (3)" in {
        val osasuoritukset = List(
          createOsakokeenSuoritus("puheenymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puhuminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("tekstinymmartaminen", "3", LocalDate.of(2011, 3, 4))
        )

        val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
        val todistusJob = createTodistusJob()

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) =>
            error.errorString.getOrElse("") should include("Osasuoritusten määrä (3) ei ole sallitulla välillä 4-4")
          case Right(_) => fail("Todistuksen luonnin olisi pitänyt epäonnistua liian vähäisen osasuoritusmäärän takia")
        }
      }

      "hylkää todistuksen, kun osasuorituksia on liian paljon (5)" in {
        val osasuoritukset = List(
          createOsakokeenSuoritus("puheenymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puhuminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("tekstinymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("kirjoittaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("rakenteetjasanasto", "3", LocalDate.of(2011, 3, 4))
        )

        val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
        val todistusJob = createTodistusJob()

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) =>
            error.errorString.getOrElse("") should include("Osasuoritusten määrä (5) ei ole sallitulla välillä 4-4")
          case Right(_) => fail("Todistuksen luonnin olisi pitänyt epäonnistua liian suuren osasuoritusmäärän takia")
        }
      }

      "hyväksyy todistuksen, kun osasuorituksia on 1 ja ensimmäisenLäsnäTilanAlkupäivä on rajapäivän jälkeen" in {
        val testDate = LocalDate.of(2026, 7, 1) // Rajapäivä
        val osasuoritukset = List(
          createOsakokeenSuoritus("puheenymmartaminen", "3", testDate)
        )

        val opiskeluoikeus = createOpiskeluoikeusWithDate(osasuoritukset, testDate)
        val todistusJob = createTodistusJob()

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) => fail(s"Virhe todistuksen luonnissa: ${error.errorString.mkString(", ")}")
          case Right(_) => // OK, testi läpi - 1 osasuoritus hyväksytään rajapäivän jälkeen
        }
      }

      "hylkää todistuksen, kun osasuorituksia on 1 ja ensimmäisenLäsnäTilanAlkupäivä on ennen rajapäivää" in {
        val testDate = LocalDate.of(2026, 6, 30) // Päivä ennen rajapäivää
        val osasuoritukset = List(
          createOsakokeenSuoritus("puheenymmartaminen", "3", testDate)
        )

        val opiskeluoikeus = createOpiskeluoikeusWithDate(osasuoritukset, testDate)
        val todistusJob = createTodistusJob()

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) =>
            error.errorString.getOrElse("") should include("Osasuoritusten määrä (1) ei ole sallitulla välillä 4-4")
          case Right(_) => fail("Todistuksen luonnin olisi pitänyt epäonnistua, koska ennen rajapäivää vaaditaan 4 osasuoritusta")
        }
      }
    }

    "Kiellettyjen arvosanojen validointi" - {
      "hylkää todistuksen, kun osasuorituksessa on arvosana Vilppi (10)" in {
        val osasuoritukset = List(
          createOsakokeenSuoritus("puheenymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puhuminen", "10", LocalDate.of(2011, 3, 4)), // Vilppi
          createOsakokeenSuoritus("tekstinymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("kirjoittaminen", "3", LocalDate.of(2011, 3, 4))
        )

        val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
        val todistusJob = createTodistusJob()

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) =>
            error.errorString.getOrElse("") should include("kielletty arvosana (10)")
          case Right(_) => fail("Todistuksen luonnin olisi pitänyt epäonnistua Vilppi-arvosanan takia")
        }
      }

      "hylkää todistuksen, kun osasuorituksessa on arvosana Keskeytetty (11)" in {
        val osasuoritukset = List(
          createOsakokeenSuoritus("puheenymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puhuminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("tekstinymmartaminen", "11", LocalDate.of(2011, 3, 4)), // Keskeytetty
          createOsakokeenSuoritus("kirjoittaminen", "3", LocalDate.of(2011, 3, 4))
        )

        val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
        val todistusJob = createTodistusJob()

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) =>
            error.errorString.getOrElse("") should include("kielletty arvosana (11)")
          case Right(_) => fail("Todistuksen luonnin olisi pitänyt epäonnistua Keskeytetty-arvosanan takia")
        }
      }

      "hyväksyy todistuksen, kun kaikki arvosanat ovat sallittuja" in {
        val osasuoritukset = List(
          createOsakokeenSuoritus("puheenymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puhuminen", "4", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("tekstinymmartaminen", "5", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("kirjoittaminen", "alle3", LocalDate.of(2011, 3, 4))
        )

        val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
        val todistusJob = createTodistusJob()

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) => fail(s"Virhe todistuksen luonnissa: ${error.errorString.mkString(", ")}")
          case Right(_) => // OK, testi läpi
        }
      }
    }

    "Template-nimen lokalisointi" - {
      "palauttaa oikean template-nimen suomen kielelle" in {
        verifyTemplateName(TodistusTemplateVariant.FI, "kielitutkinto_yleinenkielitutkinto_fi")
      }

      "palauttaa oikean template-nimen ruotsin kielelle" in {
        verifyTemplateName(TodistusTemplateVariant.SV, "kielitutkinto_yleinenkielitutkinto_sv")
      }

      "palauttaa oikean template-nimen englannin kielelle" in {
        verifyTemplateName(TodistusTemplateVariant.EN, "kielitutkinto_yleinenkielitutkinto_en")
      }
    }

    "Tekstien lokalisointi" - {
      "palauttaa taitotasokuvaukset suomeksi" in {
        verifyTaitotasokuvaukset(
          TodistusTemplateVariant.FI,
          taso6 = "Ymmärtää vaikeuksitta kaikenlaista puhuttua ja kirjoitettua kieltä.",
          taso1 = "Ymmärtää hitaasta ja selkeästä puheesta"
        )
      }

      "palauttaa taitotasokuvaukset ruotsiksi" in {
        verifyTaitotasokuvaukset(
          TodistusTemplateVariant.SV,
          taso6 = "Förstår utan svårigheter alla slag av talat och skrivet språk.",
          taso1 = "Förstår enkla och elementära uttryck vid långsamt och tydligt tal"
        )
      }

      "palauttaa taitotasokuvaukset englanniksi" in {
        verifyTaitotasokuvaukset(
          TodistusTemplateVariant.EN,
          taso6 = "Understands a wide range of spoken and written language without difficulty.",
          taso1 = "Understands in slow and clear speech simple basic expressions"
        )
      }

      "palauttaa viittomakielen tutkinnolle omat tekstit" in {
        List(
          (TodistusTemplateVariant.FI, "suomalaisen viittomakielen keskitason"),
          (TodistusTemplateVariant.SV, "mellannivå i finskt teckenspråk"),
          (TodistusTemplateVariant.EN, "Finnish Sign Language at Intermediate level")
        ).foreach { case (templateVariant, tutkinnonNimi) =>
          val todistusData = createTodistusData(templateVariant, YleisetKielitutkinnot.koulutusmoduuli("kt", "FSE"))
          val taso6 = localizationRepository.get("todistus:kielitutkinto_yleinenkielitutkinto_taitotasokuvaus_viittomakieli_6")

          todistusData.tutkinnonNimi should equal(tutkinnonNimi)
          todistusData.taitotasokuvaukset(6) should equal(taso6.get(TodistusTemplateVariant.baseLanguage(templateVariant)))
        }
      }

      "löytää tekstit kaikille tutkintokielille ja -tasoille kaikilla todistuskielillä" in {
        for {
          kieli <- List("FI", "EN", "ES", "IT", "SE", "FR", "SV", "RU", "DE", "FSE", "FSS")
          tutkintotaso <- List("pt", "kt", "yt")
          templateVariant <- List(TodistusTemplateVariant.FI, TodistusTemplateVariant.SV, TodistusTemplateVariant.EN)
        } {
          createTodistusData(templateVariant, YleisetKielitutkinnot.koulutusmoduuli(tutkintotaso, kieli)).tutkinnonNimi should not be empty
        }
      }

      "hylkää todistuksen, kun teksti puuttuu todistuksen kielellä" in {
        val localizationKey = "todistus:kielitutkinto_yleinenkielitutkinto_tutkinnon_nimi_FI_kt"
        localizationRepository.createOrUpdate(List(UpdateLocalization("sv", localizationKey, "", "koski")))

        try {
          generator.createTodistusData(mockOppija, createOpiskeluoikeus(createOsakokeet()), createTodistusJob(TodistusTemplateVariant.SV)) match {
            case Left(error) => error.errorString.get should include(s"Lokalisaatio puuttuu tai on tyhjä avaimelle '$localizationKey' kielellä 'sv'")
            case Right(_) => fail("Odotettiin virhettä")
          }
        } finally {
          localizationRepository.reset
        }
      }
    }

    "Päivämääräformatoinnin lokalisointi" - {
      "formatoi päivämäärät suomeksi (DD.MM.YYYY)" in {
        val osasuoritukset = List(
          createOsakokeenSuoritus("puheenymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puhuminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("tekstinymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("kirjoittaminen", "3", LocalDate.of(2011, 3, 4))
        )

        val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
        val todistusJob = createTodistusJob(TodistusTemplateVariant.FI)

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) => fail(s"Virhe todistuksen luonnissa: ${error.errorString.mkString(", ")}")
          case Right(_) => // OK
        }
        val todistusData = result.toOption.get.asInstanceOf[YleinenKielitutkintoTodistusData]

        // Syntymäaika suomalaisessa muodossa
        todistusData.oppijaSyntymäaika should equal("1.1.2007")
        // Allekirjoituspäivä suomalaisessa muodossa
        todistusData.allekirjoitusPäivämäärä should equal("3.1.2011")
        // Vahvistuksen viimeinen päivämäärä suomalaisessa muodossa (DD.MM.YYYY)
        todistusData.vahvistusViimeinenPäivämäärä should fullyMatch regex """\d{1,2}\.\d{1,2}\.\d{4}"""
      }

      "formatoi päivämäärät ruotsiksi (DD.MM.YYYY)" in {
        val osasuoritukset = List(
          createOsakokeenSuoritus("puheenymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puhuminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("tekstinymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("kirjoittaminen", "3", LocalDate.of(2011, 3, 4))
        )

        val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
        val todistusJob = createTodistusJob(TodistusTemplateVariant.SV)

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) => fail(s"Virhe todistuksen luonnissa: ${error.errorString.mkString(", ")}")
          case Right(_) => // OK
        }
        val todistusData = result.toOption.get.asInstanceOf[YleinenKielitutkintoTodistusData]

        // Syntymäaika ruotsalaisessa muodossa (sama kuin suomessa)
        todistusData.oppijaSyntymäaika should equal("1.1.2007")
        // Allekirjoituspäivä ruotsalaisessa muodossa
        todistusData.allekirjoitusPäivämäärä should equal("3.1.2011")
        // Vahvistuksen viimeinen päivämäärä ruotsalaisessa muodossa (DD.MM.YYYY)
        todistusData.vahvistusViimeinenPäivämäärä should fullyMatch regex """\d{1,2}\.\d{1,2}\.\d{4}"""
      }

      "formatoi päivämäärät englanniksi" in {
        val osasuoritukset = List(
          createOsakokeenSuoritus("puheenymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("puhuminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("tekstinymmartaminen", "3", LocalDate.of(2011, 3, 4)),
          createOsakokeenSuoritus("kirjoittaminen", "3", LocalDate.of(2011, 3, 4))
        )

        val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
        val todistusJob = createTodistusJob(TodistusTemplateVariant.EN)

        val result = generator.createTodistusData(
          mockOppija,
          opiskeluoikeus,
          todistusJob
        )

        result match {
          case Left(error) => fail(s"Virhe todistuksen luonnissa: ${error.errorString.mkString(", ")}")
          case Right(_) => // OK
        }
        val todistusData = result.toOption.get.asInstanceOf[YleinenKielitutkintoTodistusData]

        // Syntymäaika edelleen speksatussa muodossa suomi/ruotsi-tyyliin
        todistusData.oppijaSyntymäaika should equal("1.1.2007")
        // Allekirjoituspäivä englantilaisessa muodossa (Dth of Month, YYYY)
        todistusData.allekirjoitusPäivämäärä should equal("3rd of January, 2011")
        // Vahvistuksen viimeinen päivämäärä englantilaisessa muodossa (D Month YYYY)
        todistusData.vahvistusViimeinenPäivämäärä should fullyMatch regex """\d{1,2} [A-Z][a-z]+ \d{4}"""
      }

      "formatoi allekirjoitukseen eri päivämääriä englanniksi oikeilla järjestyslukusuffikseilla" in {
        // Testaa eri päiviä jotta varmistetaan oikeat suffiksit (st, nd, rd, th)
        val testCases = List(
          (1, "1st"),
          (2, "2nd"),
          (3, "3rd"),
          (4, "4th"),
          (21, "21st"),
          (22, "22nd"),
          (23, "23rd"),
          (31, "31st")
        )

        testCases.foreach { case (day, expectedPrefix) =>
          val testDate = LocalDate.of(2011, 1, day)
          val osasuoritukset = List(
            createOsakokeenSuoritus("puheenymmartaminen", "3", testDate),
            createOsakokeenSuoritus("puhuminen", "3", testDate),
            createOsakokeenSuoritus("tekstinymmartaminen", "3", testDate),
            createOsakokeenSuoritus("kirjoittaminen", "3", testDate)
          )

          // Luo opiskeluoikeus jossa ensimmäinen läsnä-tila alkaa testipäivänä
          val arviointipäivä = testDate
          val opiskeluoikeusRaw = KielitutkinnonOpiskeluoikeus(
            oid = Some("1.2.246.562.15.00000000001"),
            tila = KielitutkinnonOpiskeluoikeudenTila(
              opiskeluoikeusjaksot = List(
                KielitutkinnonOpiskeluoikeudenOpiskeluoikeusjakso(
                  alku = testDate,
                  tila = Koodistokoodiviite("lasna", "koskiopiskeluoikeudentila")
                )
              )
            ),
            suoritukset = List(
              YleisenKielitutkinnonSuoritus(
                koulutusmoduuli = YleinenKielitutkinto(
                  tunniste = Koodistokoodiviite("kt", "ykitutkintotaso"),
                  kieli = Koodistokoodiviite("FI", "kieli")
                ),
                toimipiste = OidOrganisaatio(YleinenKielitutkintoOrg.organisaatio),
                järjestäjä = OidOrganisaatio(MockOrganisaatiot.varsinaisSuomenKansanopistoToimipiste),
                vahvistus = Some(Päivämäärävahvistus(
                  päivä = arviointipäivä,
                  myöntäjäOrganisaatio = OidOrganisaatio(MockOrganisaatiot.helsinginKaupunki)
                )),
                osasuoritukset = Some(osasuoritukset),
                yleisarvosana = None
              )
            )
          )

          // Aja serialisoinnin ja deserialisoinnin läpi, jotta opiskeluoikeudessa esim. koodiarvot lokalisoidaan
          val jsonString = JsonMethods.pretty(JsonSerializer.serializeWithRoot(opiskeluoikeusRaw))
          val opiskeluoikeus = app.validatingAndResolvingExtractor.extract[KielitutkinnonOpiskeluoikeus](strictDeserialization)(JsonMethods.parse(jsonString)).getOrElse(throw new InternalError("Bad test data"))

          val todistusJob = createTodistusJob(TodistusTemplateVariant.EN)

          val result = generator.createTodistusData(
            mockOppija,
            opiskeluoikeus,
            todistusJob
          )

          result match {
            case Left(error) => fail(s"Virhe todistuksen luonnissa: ${error.errorString.mkString(", ")}")
            case Right(_) => // OK
          }
          val todistusData = result.toOption.get.asInstanceOf[YleinenKielitutkintoTodistusData]
          todistusData.allekirjoitusPäivämäärä should startWith(expectedPrefix)
        }
      }
    }
  }

  private def createTodistusJob(templateVariant: TodistusTemplateVariant.TodistusTemplateVariant = TodistusTemplateVariant.FI): TodistusJob = {
    TodistusJob(
      id = "1",
      userOid = Some(mockOppija.oid),
      oppijaOid = mockOppija.oid,
      opiskeluoikeusOid = "1.2.246.562.15.00000000001",
      templateVariant = templateVariant,
      opiskeluoikeusVersionumero = Some(1),
      oppijaHenkilötiedotHash = Some("xxx"),
      isStamped = !TodistusTemplateVariant.printVariants.contains(templateVariant),
      state = TodistusState.GENERATING_RAW_PDF,
      createdAt = LocalDate.now().atStartOfDay()
    )
  }

  private def createOpiskeluoikeus(
    osasuoritukset: List[YleisenKielitutkinnonOsakokeenSuoritus],
    koulutusmoduuli: YleisenKielitutkinnonKoulutusmoduuli = YleisetKielitutkinnot.koulutusmoduuli("kt", "FI")
  ): KielitutkinnonOpiskeluoikeus = {
    val arviointipäivä = LocalDate.of(2011, 3, 4)

    val opiskeluoikeus = KielitutkinnonOpiskeluoikeus(
      oid = Some(oidGenerator.generateKoskiOid(mockOppija.oid)),
      tila = KielitutkinnonOpiskeluoikeudenTila(
        opiskeluoikeusjaksot = List(
          KielitutkinnonOpiskeluoikeudenOpiskeluoikeusjakso(
            alku = LocalDate.of(2011, 1, 3),
            tila = Koodistokoodiviite("lasna", "koskiopiskeluoikeudentila")
          ),
          KielitutkinnonOpiskeluoikeudenOpiskeluoikeusjakso(
            alku = arviointipäivä,
            tila = Koodistokoodiviite("hyvaksytystisuoritettu", "koskiopiskeluoikeudentila")
          )
        )
      ),
      suoritukset = List(
        YleisenKielitutkinnonSuoritus(
          koulutusmoduuli = koulutusmoduuli,
          toimipiste = OidOrganisaatio(YleinenKielitutkintoOrg.organisaatio),
          järjestäjä = OidOrganisaatio(MockOrganisaatiot.varsinaisSuomenKansanopistoToimipiste),
          vahvistus = Some(Päivämäärävahvistus(
            päivä = arviointipäivä,
            myöntäjäOrganisaatio = OidOrganisaatio(MockOrganisaatiot.helsinginKaupunki)
          )),
          osasuoritukset = Some(osasuoritukset),
          yleisarvosana = None
        )
      )
    )

    // Aja serialisoinnin ja deserialisoinnin läpi, jotta opiskeluoikeudessa esim. koodiarvot lokalisoidaan
    val jsonString = JsonMethods.pretty(JsonSerializer.serializeWithRoot(opiskeluoikeus))

    app.validatingAndResolvingExtractor.extract[KielitutkinnonOpiskeluoikeus](strictDeserialization)(JsonMethods.parse(jsonString)).getOrElse(throw new InternalError("Bad test data"))
  }

  private def createOpiskeluoikeusWithDate(osasuoritukset: List[YleisenKielitutkinnonOsakokeenSuoritus], ensimmäisenLäsnäTilanAlkupäivä: LocalDate): KielitutkinnonOpiskeluoikeus = {
    val arviointipäivä = ensimmäisenLäsnäTilanAlkupäivä.plusDays(60)

    val opiskeluoikeus = KielitutkinnonOpiskeluoikeus(
      oid = Some(oidGenerator.generateKoskiOid(mockOppija.oid)),
      tila = KielitutkinnonOpiskeluoikeudenTila(
        opiskeluoikeusjaksot = List(
          KielitutkinnonOpiskeluoikeudenOpiskeluoikeusjakso(
            alku = ensimmäisenLäsnäTilanAlkupäivä,
            tila = Koodistokoodiviite("lasna", "koskiopiskeluoikeudentila")
          ),
          KielitutkinnonOpiskeluoikeudenOpiskeluoikeusjakso(
            alku = arviointipäivä,
            tila = Koodistokoodiviite("hyvaksytystisuoritettu", "koskiopiskeluoikeudentila")
          )
        )
      ),
      suoritukset = List(
        YleisenKielitutkinnonSuoritus(
          koulutusmoduuli = YleinenKielitutkinto(
            tunniste = Koodistokoodiviite("kt", "ykitutkintotaso"),
            kieli = Koodistokoodiviite("FI", "kieli")
          ),
          toimipiste = OidOrganisaatio(YleinenKielitutkintoOrg.organisaatio),
          järjestäjä = OidOrganisaatio(MockOrganisaatiot.varsinaisSuomenKansanopistoToimipiste),
          vahvistus = Some(Päivämäärävahvistus(
            päivä = arviointipäivä,
            myöntäjäOrganisaatio = OidOrganisaatio(MockOrganisaatiot.helsinginKaupunki)
          )),
          osasuoritukset = Some(osasuoritukset),
          yleisarvosana = None
        )
      )
    )

    // Aja serialisoinnin ja deserialisoinnin läpi, jotta opiskeluoikeudessa esim. koodiarvot lokalisoidaan
    val jsonString = JsonMethods.pretty(JsonSerializer.serializeWithRoot(opiskeluoikeus))

    app.validatingAndResolvingExtractor.extract[KielitutkinnonOpiskeluoikeus](strictDeserialization)(JsonMethods.parse(jsonString)).getOrElse(throw new InternalError("Bad test data"))
  }

  private def createOsakokeenSuoritus(
    tyyppi: String,
    arvosana: String,
    arviointipäivä: LocalDate
  ): YleisenKielitutkinnonOsakokeenSuoritus = {
    YleisenKielitutkinnonOsakokeenSuoritus(
      koulutusmoduuli = YleisenKielitutkinnonOsakoe(
        tunniste = Koodistokoodiviite(tyyppi, "ykisuorituksenosa")
      ),
      arviointi = Some(List(
        YleisenKielitutkinnonOsakokeenArviointi(
          arvosana = Koodistokoodiviite(arvosana, "ykiarvosana"),
          päivä = arviointipäivä
        )
      ))
    )
  }

  private def createOsakokeenSuoritusMultipleArvioinnit(
    tyyppi: String,
    arvioinnit: List[(String, LocalDate)]
  ): YleisenKielitutkinnonOsakokeenSuoritus = {
    YleisenKielitutkinnonOsakokeenSuoritus(
      koulutusmoduuli = YleisenKielitutkinnonOsakoe(
        tunniste = Koodistokoodiviite(tyyppi, "ykisuorituksenosa")
      ),
      arviointi = Some(arvioinnit.map { case (arvosana, päivä) =>
        YleisenKielitutkinnonOsakokeenArviointi(
          arvosana = Koodistokoodiviite(arvosana, "ykiarvosana"),
          päivä = päivä
        )
      })
    )
  }

  private def createOsakokeet(): List[YleisenKielitutkinnonOsakokeenSuoritus] =
    List("puheenymmartaminen", "puhuminen", "tekstinymmartaminen", "kirjoittaminen")
      .map(createOsakokeenSuoritus(_, "3", LocalDate.of(2011, 3, 4)))

  private def createTodistusData(
    templateVariant: TodistusTemplateVariant.TodistusTemplateVariant,
    koulutusmoduuli: YleisenKielitutkinnonKoulutusmoduuli = YleisetKielitutkinnot.koulutusmoduuli("kt", "FI")
  ): YleinenKielitutkintoTodistusData =
    generator.createTodistusData(mockOppija, createOpiskeluoikeus(createOsakokeet(), koulutusmoduuli), createTodistusJob(templateVariant)) match {
      case Left(error) => fail(s"Virhe todistuksen luonnissa: ${error.errorString.mkString(", ")}")
      case Right(todistusData) => todistusData.asInstanceOf[YleinenKielitutkintoTodistusData]
    }

  private def verifyTaitotasokuvaukset(templateVariant: TodistusTemplateVariant.TodistusTemplateVariant, taso6: String, taso1: String): Unit = {
    val todistusData = createTodistusData(templateVariant)
    todistusData.taitotasokuvaukset.keySet should equal(Set(1, 2, 3, 4, 5, 6))
    todistusData.taitotasokuvaukset(6) should startWith(taso6)
    todistusData.taitotasokuvaukset(1) should startWith(taso1)
  }

  private def verifyTemplateName(templateVariant: TodistusTemplateVariant.TodistusTemplateVariant, expectedTemplateName: String): Unit = {
    val osasuoritukset = List(
      createOsakokeenSuoritus("puheenymmartaminen", "3", LocalDate.of(2011, 3, 4)),
      createOsakokeenSuoritus("puhuminen", "3", LocalDate.of(2011, 3, 4)),
      createOsakokeenSuoritus("tekstinymmartaminen", "3", LocalDate.of(2011, 3, 4)),
      createOsakokeenSuoritus("kirjoittaminen", "3", LocalDate.of(2011, 3, 4))
    )

    val opiskeluoikeus = createOpiskeluoikeus(osasuoritukset)
    val todistusJob = TodistusJob(
      id = "1",
      userOid = Some(mockOppija.oid),
      oppijaOid = mockOppija.oid,
      opiskeluoikeusOid = "1.2.246.562.15.00000000001",
      templateVariant = templateVariant,
      opiskeluoikeusVersionumero = Some(1),
      oppijaHenkilötiedotHash = Some("xxx"),
      isStamped = !TodistusTemplateVariant.printVariants.contains(templateVariant),
      state = TodistusState.GENERATING_RAW_PDF,
      createdAt = LocalDate.now().atStartOfDay()
    )

    val result = generator.createTodistusData(
      mockOppija,
      opiskeluoikeus,
      todistusJob
    )

    result match {
      case Left(error) => fail(s"Virhe todistuksen luonnissa: ${error.errorString.mkString(", ")}")
      case Right(_) => // OK
    }
    val todistusData = result.toOption.get.asInstanceOf[YleinenKielitutkintoTodistusData]
    todistusData.templateName should equal(expectedTemplateName)
  }
}
