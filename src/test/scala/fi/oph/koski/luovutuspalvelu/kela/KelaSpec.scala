package fi.oph.koski.luovutuspalvelu.kela

import fi.oph.koski.api.misc.OpiskeluoikeusTestMethodsAmmatillinen
import fi.oph.koski.documentation.ExampleData.opiskeluoikeusMitätöity
import fi.oph.koski.documentation.{EuropeanSchoolOfHelsinkiExampleData, ExamplesIB, ExamplesPerusopetus, ExamplesVapaaSivistystyöKotoutuskoulutus2022}
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.json.JsonSerializer
import org.json4s.{JArray, JObject, JValue}
import org.json4s.jackson.JsonMethods
import fi.oph.koski.koskiuser.MockUsers
import fi.oph.koski.log.{AccessLogTester, AuditLogTester}
import fi.oph.koski.fixture.AmmatillinenOpiskeluoikeusTestData
import fi.oph.koski.luovutuspalvelu.HetuRequest
import fi.oph.koski.organisaatio.MockOrganisaatiot.{EuropeanSchoolOfHelsinki, MuuKuinSäänneltyKoulutusToimija, stadinAmmattiopisto}
import fi.oph.koski.schema.LocalizedString.finnish
import fi.oph.koski.schema
import fi.oph.koski.ytr.MockYtrClient
import fi.oph.koski.{KoskiApplicationForTests, KoskiHttpSpec}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.{BeforeAndAfterAll, BeforeAndAfterEach}

import java.time.LocalDate
import scala.language.reflectiveCalls

class KelaSpec
  extends AnyFreeSpec
    with KoskiHttpSpec
    with OpiskeluoikeusTestMethodsAmmatillinen
    with Matchers
    with BeforeAndAfterAll
    with BeforeAndAfterEach {

  private val kelaCertificateHeaders: Headers = Map(
    "x-amzn-mtls-clientcert-subject" -> "CN=kela",
    "x-amzn-mtls-clientcert-serial-number" -> "123",
    "x-amzn-mtls-clientcert-issuer" -> "CN=mock-issuer",
    "X-Forwarded-For" -> "0.0.0.0"
  )

  private val kelaSuppeatCertificateHeaders: Headers = Map(
    "x-amzn-mtls-clientcert-subject" -> "CN=kela-suppeat",
    "x-amzn-mtls-clientcert-serial-number" -> "123",
    "x-amzn-mtls-clientcert-issuer" -> "CN=mock-issuer",
    "X-Forwarded-For" -> "0.0.0.0"
  )

  private val viranomainenIlmanKelaRooliaCertificateHeaders: Headers = Map(
    "x-amzn-mtls-clientcert-subject" -> "CN=viranomainen-ilman-kela-roolia",
    "x-amzn-mtls-clientcert-serial-number" -> "123",
    "x-amzn-mtls-clientcert-issuer" -> "CN=mock-issuer",
    "X-Forwarded-For" -> "0.0.0.0"
  )

  override def afterEach(): Unit = {
    super.afterEach()
    MockYtrClient.reset()
  }

  "Kelan yhden oppijan rajapinta" - {
    "Yhden oppijan hakeminen onnistuu ja tuottaa auditlog viestin" in {
      AuditLogTester.clearMessages()
      postHetu(KoskiSpecificMockOppijat.amis.hetu.get) {
        verifyResponseStatusOk()
        AuditLogTester.verifyLastAuditLogMessageForOperation(Map("operation" -> "OPISKELUOIKEUS_KATSOMINEN", "target" -> Map("oppijaHenkiloOid" -> KoskiSpecificMockOppijat.amis.oid)))
      }
    }
    "Palautetaan 400 jos pyyntö tehdään epävalidilla hetulla" in {
      postHetu("230305A015A") {
        verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.henkilötiedot.hetu("Virheellinen tarkistusmerkki hetussa: 230305A015A"))
      }
    }
    "Palautetaan 403 viranomaiselle, jolla on lukuoikeuksia mutta ei Kela-roolia" in {
      post(
        "api/luovutuspalvelu/kela/hetu",
        JsonSerializer.writeWithRoot(HetuRequest(KoskiSpecificMockOppijat.amis.hetu.get)),
        headers = viranomainenIlmanKelaRooliaCertificateHeaders ++ jsonContent
      ) {
        verifyResponseStatus(403, KoskiErrorCategory.forbidden())
      }
    }
    "Korkeakoulun opiskeluoikeudet haetaan Virrasta ja palautetaan Kelalle" in {
      postHetu(KoskiSpecificMockOppijat.monimutkainenKorkeakoululainen.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)

        oppija.henkilö.hetu should equal(KoskiSpecificMockOppijat.monimutkainenKorkeakoululainen.hetu)

        val korkeakoulut = oppija.opiskeluoikeudet.collect { case oo: KelaKorkeakoulunOpiskeluoikeus => oo }
        korkeakoulut should not be empty
        oppija.opiskeluoikeudet.map(_.tyyppi.koodiarvo).distinct should equal(
          List(schema.OpiskeluoikeudenTyyppi.korkeakoulutus.koodiarvo)
        )

        korkeakoulut.flatMap(_.lähdejärjestelmänId) should contain("1927")

        val ilmoittautumispäivät = korkeakoulut
          .flatMap(_.lisätiedot)
          .flatMap(_.lukukausiIlmoittautuminen)
          .flatMap(_.ilmoittautumisjaksot)
          .flatMap(_.ilmoittautumispäivä)
        ilmoittautumispäivät should not be empty
      }
    }
    "Oppija, joka löytyy vain Virrasta, eikä oppijanumerorekisteristä, palautetaan" in {
      postHetu("010190-4473") {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        oppija.henkilö.hetu should equal(Some("010190-4473"))
        oppija.opiskeluoikeudet.map(_.tyyppi.koodiarvo) should contain(schema.OpiskeluoikeudenTyyppi.korkeakoulutus.koodiarvo)
      }
    }
    "Oppija, joka löytyy vain YTR:stä, eikä oppijanumerorekisteristä, palautetaan" in {
      postHetu("120872-781Y") {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        oppija.henkilö.hetu should equal(Some("120872-781Y"))
        oppija.opiskeluoikeudet.map(_.tyyppi.koodiarvo) should contain(schema.OpiskeluoikeudenTyyppi.ylioppilastutkinto.koodiarvo)
      }
    }
    "Opintosuorituksen laji välitetään, jotta \"ei huomioitava\" -suoritukset erottuvat" in {
      postHetu(KoskiSpecificMockOppijat.virtaLiikkuvuus.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)

        def lajit(osasuoritukset: List[KelaKorkeakoulunOpintojaksonOsasuoritus]): List[String] =
          osasuoritukset.flatMap(o => o.laji.map(_.koodiarvo).toList ++ lajit(o.osasuoritukset.getOrElse(Nil)))

        val kaikkiLajit = oppija.opiskeluoikeudet
          .collect { case oo: KelaKorkeakoulunOpiskeluoikeus => oo }
          .flatMap(_.suoritukset)
          .flatMap {
            case s: KelaKorkeakoulunOpintojaksonSuoritus =>
              s.laji.map(_.koodiarvo).toList ++ lajit(s.osasuoritukset.getOrElse(Nil))
            case s: KelaKorkeakoulututkinnonSuoritus => lajit(s.osasuoritukset.getOrElse(Nil))
            case s: KelaMuuKorkeakoulunSuoritus => lajit(s.osasuoritukset.getOrElse(Nil))
          }

        kaikkiLajit should contain("2")
        kaikkiLajit should contain("3")
      }
    }
    "Opintosuorituksen lähdeorganisaatio välitetään hyväksiluettujen tunnistamiseksi" in {
      postHetu(KoskiSpecificMockOppijat.virtaFuusio.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)

        def lähteet(osasuoritukset: List[KelaKorkeakoulunOpintojaksonOsasuoritus]): List[KelaKorkeakoulunLähdeorganisaatio] =
          osasuoritukset.flatMap(o => o.lähdeorganisaatio.toList ++ lähteet(o.osasuoritukset.getOrElse(Nil)))

        val kaikki = oppija.opiskeluoikeudet
          .collect { case oo: KelaKorkeakoulunOpiskeluoikeus => oo }
          .flatMap(_.suoritukset)
          .flatMap {
            case s: KelaKorkeakoulunOpintojaksonSuoritus =>
              s.lähdeorganisaatio.toList ++ lähteet(s.osasuoritukset.getOrElse(Nil))
            case s: KelaKorkeakoulututkinnonSuoritus => lähteet(s.osasuoritukset.getOrElse(Nil))
            case s: KelaMuuKorkeakoulunSuoritus => lähteet(s.osasuoritukset.getOrElse(Nil))
          }

        kaikki.map(_.koodi).distinct should contain allOf ("01915", "UK")
        kaikki.find(_.koodi == "01915").get.oppilaitos should not be empty
        kaikki.find(_.koodi == "UK").get.oppilaitos shouldBe None
      }
    }
    "Virran julkinen lisätieto palautetaan Kelalle, vaikka se ei näy muualla" in {
      postHetu(KoskiSpecificMockOppijat.virtaFuusio.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)

        def lisätiedot(osasuoritukset: List[KelaKorkeakoulunOpintojaksonOsasuoritus]): List[String] =
          osasuoritukset.flatMap(o => o.lisätieto.map(_.get("fi")).toList ++ lisätiedot(o.osasuoritukset.getOrElse(Nil)))

        val kaikki = oppija.opiskeluoikeudet
          .collect { case oo: KelaKorkeakoulunOpiskeluoikeus => oo }
          .flatMap(_.suoritukset)
          .flatMap {
            case s: KelaKorkeakoulunOpintojaksonSuoritus =>
              s.lisätieto.map(_.get("fi")).toList ++ lisätiedot(s.osasuoritukset.getOrElse(Nil))
            case s: KelaKorkeakoulututkinnonSuoritus =>
              s.lisätieto.map(_.get("fi")).toList ++ lisätiedot(s.osasuoritukset.getOrElse(Nil))
            case s: KelaMuuKorkeakoulunSuoritus => lisätiedot(s.osasuoritukset.getOrElse(Nil))
          }

        kaikki should contain("Täydennyskurssi I")
      }
    }
    "Korkeakoulun suoritusten arviointi välitetään päivämäärällä ja hyväksytty-tiedolla" in {
      postHetu(KoskiSpecificMockOppijat.dippainssi.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)

        def arvioinnit(osasuoritukset: List[KelaKorkeakoulunOpintojaksonOsasuoritus]): List[(String, Option[List[KelaKorkeakoulunArviointi]])] =
          osasuoritukset.flatMap(o =>
            (o.koulutusmoduuli.tunniste.koodiarvo -> o.arviointi) :: arvioinnit(o.osasuoritukset.getOrElse(Nil))
          )

        val kaikki = oppija.opiskeluoikeudet
          .collect { case oo: KelaKorkeakoulunOpiskeluoikeus => oo }
          .flatMap(_.suoritukset)
          .flatMap {
            case s: KelaKorkeakoulunOpintojaksonSuoritus =>
              (s.koulutusmoduuli.tunniste.koodiarvo -> s.arviointi) :: arvioinnit(s.osasuoritukset.getOrElse(Nil))
            case s: KelaKorkeakoulututkinnonSuoritus =>
              (s.koulutusmoduuli.tunniste.koodiarvo -> s.arviointi) :: arvioinnit(s.osasuoritukset.getOrElse(Nil))
            case s: KelaMuuKorkeakoulunSuoritus => arvioinnit(s.osasuoritukset.getOrElse(Nil))
          }
          .toMap

        kaikki("751101") should equal(Some(List(KelaKorkeakoulunArviointi(hyväksytty = true, päivä = LocalDate.of(2016, 3, 22)))))
        kaikki("Kul-49.3400") should equal(Some(List(KelaKorkeakoulunArviointi(hyväksytty = true, päivä = LocalDate.of(2014, 5, 30)))))
      }
    }
    "Virran katkoksesta palautetaan virhe eikä vaillinaista dataa" in {
      postHetu(KoskiSpecificMockOppijat.virtaEiVastaa.hetu.get) {
        verifyResponseStatus(503, KoskiErrorCategory.unavailable.virta())
      }
    }

    "Palautetaan 404 jos opiskelijalla ei ole ollenkaan Kelaa kiinnostavia opiskeluoikeuksia" in {
      postHetu(KoskiSpecificMockOppijat.taiteenPerusopetusAloitettu.hetu.get) {
        verifyResponseStatus(404, KoskiErrorCategory.notFound.oppijaaEiLöydyTaiEiOikeuksia("Oppijaa (hetu) ei löydy tai käyttäjällä ei ole oikeuksia tietojen katseluun."))
      }
    }
    "Oppijan opiskeluoikeuksista filtteröidään pois sellaiset opiskeluoikeuden tyypit jotka ei kiinnosta Kelaa" in {
      postHetu(KoskiSpecificMockOppijat.kelaErityyppisiaOpiskeluoikeuksia.hetu.get) {
        verifyResponseStatusOk()
        val response = JsonSerializer.parse[KelaOppija](body)

        response.henkilö.hetu should equal(KoskiSpecificMockOppijat.kelaErityyppisiaOpiskeluoikeuksia.hetu)
        response.opiskeluoikeudet.map(_.tyyppi.koodiarvo).sorted should equal(List(schema.OpiskeluoikeudenTyyppi.esiopetus.koodiarvo, schema.OpiskeluoikeudenTyyppi.perusopetus.koodiarvo, schema.OpiskeluoikeudenTyyppi.perusopetus.koodiarvo, schema.OpiskeluoikeudenTyyppi.ylioppilastutkinto.koodiarvo))
      }
    }
    "Palauttaa TUVA opiskeluoikeuden tiedot" in {
      postHetu(KoskiSpecificMockOppijat.tuva.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        oppija.opiskeluoikeudet.length should be(1)

        val tuvaOpiskeluoikeus = oppija.opiskeluoikeudet.last match {
          case x: KelaTutkintokoulutukseenValmentavanOpiskeluoikeus => x
        }
        tuvaOpiskeluoikeus.oppilaitos.get.oid shouldBe "1.2.246.562.10.52251087186"
        tuvaOpiskeluoikeus.koulutustoimija.get.oid shouldBe "1.2.246.562.10.346830761110"
        tuvaOpiskeluoikeus.järjestämislupa.koodiarvo shouldBe "ammatillinen"
        tuvaOpiskeluoikeus.tila.opiskeluoikeusjaksot.last.tila.koodiarvo shouldBe "valmistunut"
        tuvaOpiskeluoikeus.suoritukset.length shouldBe 1
        tuvaOpiskeluoikeus.suoritukset.head.koulutusmoduuli.tunniste.koodiarvo shouldBe "999908"
        tuvaOpiskeluoikeus.suoritukset.head.koulutusmoduuli.perusteenDiaarinumero.get shouldBe "OPH-1488-2021"
        tuvaOpiskeluoikeus.suoritukset.head.koulutusmoduuli.laajuus.get.arvo shouldBe 12.0
        tuvaOpiskeluoikeus.suoritukset.head.osasuoritukset.get.length shouldBe 7
      }
    }

    "Palauttaa VST lukutaitokoulutuksen tiedot" in {
      postHetu(KoskiSpecificMockOppijat.vapaaSivistystyöLukutaitoKoulutus.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)

        val vstOpiskeluoikeus = oppija.opiskeluoikeudet.collectFirst {
          case x: KelaVapaanSivistystyönOpiskeluoikeus => x
        }

        vstOpiskeluoikeus.get.oppilaitos.get.oid shouldBe "1.2.246.562.10.31915273374"
      }
    }

    "Palauttaa oppijan, jolla pelkkä YO-opiskeluoikeus, tiedot" in {
      val pelkkäYo = KoskiSpecificMockOppijat.ylioppilas
      postHetu(pelkkäYo.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        oppija.opiskeluoikeudet.length should be(1)
        val opiskeluoikeus = oppija.opiskeluoikeudet.collectFirst { case oo: KelaYlioppilastutkinnonOpiskeluoikeus => oo }.get

        opiskeluoikeus.oid should be (None)
        opiskeluoikeus.tyyppi should be (schema.OpiskeluoikeudenTyyppi.ylioppilastutkinto)
        opiskeluoikeus.suoritukset.length shouldBe 1
      }
    }

    "Palauttaa TUVA-perusopetuksen erityisen tuen jaksot" in {
      postHetu(KoskiSpecificMockOppijat.tuvaPerus.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        oppija.opiskeluoikeudet.length should be(1)

        val tuvaOpiskeluoikeus = oppija.opiskeluoikeudet.last match {
          case x: KelaTutkintokoulutukseenValmentavanOpiskeluoikeus => x
        }
        tuvaOpiskeluoikeus.järjestämislupa.koodiarvo shouldBe "perusopetus"
        tuvaOpiskeluoikeus.lisätiedot.get.erityisenTuenPäätökset.get should have length (1)
      }
    }

    "Palauttaa perusopetuksen erityisen tuen jaksot" in {
      postHetu(KoskiSpecificMockOppijat.kelaErityyppisiaOpiskeluoikeuksia.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)

        val perusopetus = oppija.opiskeluoikeudet collectFirst  {
          case x: KelaPerusopetuksenOpiskeluoikeus if x.lisätiedot.isDefined => x
        }

        perusopetus.get.lisätiedot.get.erityisenTuenPäätökset.get should have length (1)
        perusopetus.get.lisätiedot.get.erityisenTuenPäätökset.get.head.opiskeleeToimintaAlueittain should be (true)
      }
    }

    "Palauttaa perusopetuksen uudet lisätietokentät" in {
      postHetu(KoskiSpecificMockOppijat.kelaPerusopetusUusillaLisätiedoilla.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)

        val perusopetus = oppija.opiskeluoikeudet collectFirst {
          case x: KelaPerusopetuksenOpiskeluoikeus if x.lisätiedot.isDefined => x
        }

        perusopetus shouldNot be(None)
        val lisätiedot = perusopetus.get.lisätiedot.get

        lisätiedot.opetuksenJärjestäminenVammanSairaudenTaiRajoitteenPerusteella shouldNot be(None)
        lisätiedot.opetuksenJärjestäminenVammanSairaudenTaiRajoitteenPerusteella.get should have length 1

        lisätiedot.toimintaAlueittainOpiskelu shouldNot be(None)
        lisätiedot.toimintaAlueittainOpiskelu.get should have length 1
      }
    }

    "Palauttaa tiedon 'täydentääTutkintoa' kun kyseessä on Muu ammatillinen koulutus" in {
      postHetu(KoskiSpecificMockOppijat.muuAmmatillinen.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        oppija.opiskeluoikeudet.length.shouldBe(1)
        oppija.opiskeluoikeudet.head.suoritukset.length.shouldBe(1)
        val suoritus = oppija.opiskeluoikeudet.head.suoritukset.head.asInstanceOf[KelaAmmatillinenPäätasonSuoritus]
        suoritus.täydentääTutkintoa.isEmpty.shouldEqual(false)
        suoritus.tyyppi.koodiarvo.shouldEqual("muuammatillinenkoulutus")
      }
    }

    "Palauttaa tiedot 'tutkinto' ja 'päättymispäivä' kun kyseessä on Näyttötutkintoon valmistava" in {
      postHetu(KoskiSpecificMockOppijat.erikoisammattitutkinto.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        oppija.opiskeluoikeudet.length.shouldBe(1)
        oppija.opiskeluoikeudet.head.suoritukset.length.shouldBe(2)
        val suoritus = oppija.opiskeluoikeudet.head.suoritukset.head.asInstanceOf[KelaAmmatillinenPäätasonSuoritus]
        suoritus.tutkinto.isEmpty.shouldEqual(false)
        suoritus.tyyppi.koodiarvo.shouldEqual("nayttotutkintoonvalmistavakoulutus")
        suoritus.päättymispäivä.isEmpty.shouldEqual(false)
      }
    }

    "Palauttaa tiedon oppisopimuksen purkamisesta" in {
      postHetu(KoskiSpecificMockOppijat.reformitutkinto.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        oppija.opiskeluoikeudet.length.shouldBe(1)
        oppija.opiskeluoikeudet.head.suoritukset.length.shouldBe(1)
        val suoritus = oppija.opiskeluoikeudet.head.suoritukset.head.asInstanceOf[KelaAmmatillinenPäätasonSuoritus]
        suoritus.osaamisenHankkimistavat.map(oht => oht.length).shouldBe(Some(2))
        suoritus.osaamisenHankkimistavat.map(oht => oht.last.osaamisenHankkimistapa.isInstanceOf[KelaOppisopimuksellinenOsaamisenHankkimistapa]).shouldBe(Some(true))
        val hankkimistapa = suoritus.osaamisenHankkimistavat.map(oht => oht.last.osaamisenHankkimistapa.asInstanceOf[KelaOppisopimuksellinenOsaamisenHankkimistapa])
        hankkimistapa.get.oppisopimus.oppisopimuksenPurkaminen.exists(_.päivä.equals(LocalDate.of(2013, 3, 20))).shouldBe(true)

        suoritus.koulutussopimukset.get.head.työssäoppimispaikanYTunnus shouldBe Some("1572860-0")
      }
    }

    "Palauttaa vaativan erityisen tuen yhteydessä järjestettävä majoitus -tiedon" - {
      "Kelan laajoilla oikeksilla" in {
        postHetu(KoskiSpecificMockOppijat.amis.hetu.get) {
          verifyResponseStatusOk()
          val oppija = JsonSerializer.parse[KelaOppija](body)
          oppija.opiskeluoikeudet.length.shouldBe(1)
          oppija.opiskeluoikeudet.head.suoritukset.length.shouldBe(1)
          oppija.opiskeluoikeudet.head.lisätiedot.get.asInstanceOf[KelaAmmatillisenOpiskeluoikeudenLisätiedot].vaativanErityisenTuenYhteydessäJärjestettäväMajoitus shouldBe (Some(
            List(KelaAikajakso(LocalDate.of(2012, 9, 1), Some(LocalDate.of(2013, 9, 1))))
          ))
        }
      }

      "Kelan suppeilla oikeksilla" in {
        postHetu(KoskiSpecificMockOppijat.amis.hetu.get, useSuppeatOikeudet = true) {
          verifyResponseStatusOk()
          val oppija = JsonSerializer.parse[KelaOppija](body)
          oppija.opiskeluoikeudet.length.shouldBe(1)
          oppija.opiskeluoikeudet.head.suoritukset.length.shouldBe(1)
          oppija.opiskeluoikeudet.head.lisätiedot.get.asInstanceOf[KelaAmmatillisenOpiskeluoikeudenLisätiedot].vaativanErityisenTuenYhteydessäJärjestettäväMajoitus shouldBe (Some(
            List(KelaAikajakso(LocalDate.of(2012, 9, 1), Some(LocalDate.of(2013, 9, 1))))
          ))
        }
      }
    }

    "Ei palauta mitätöityä opiskeluoikeutta" in {
      postHetu(KoskiSpecificMockOppijat.lukiolainen.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        oppija.opiskeluoikeudet.length should be(2)
      }
    }

    "Palauttaa rikkinäisen opiskeluoikeuden" in {
      postHetu(KoskiSpecificMockOppijat.kelaRikkinäinenOpiskeluoikeus.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        oppija.opiskeluoikeudet.length should be(1)

        val opiskeluoikeus = oppija.opiskeluoikeudet.last match {
          case x: KelaAmmatillinenOpiskeluoikeus => x
        }
        opiskeluoikeus.lisätiedot.get.majoitus.get.head shouldBe KelaAikajakso(
          alku = LocalDate.of(2022, 1, 1),
          loppu = Some(LocalDate.of(2020, 12, 31))
        )
        opiskeluoikeus.suoritukset.head.suoritustapa.get.koodiarvo shouldBe "rikkinäinenKoodi"
        opiskeluoikeus.suoritukset.head.osasuoritukset.get.head.lisätiedot.get.size shouldBe 1
        opiskeluoikeus.suoritukset.head.osasuoritukset.get.head.lisätiedot.get.head.tunniste.koodiarvo shouldBe "mukautettu"
      }
    }
    "Jos YTR-rajapinta palauttaa virheen, ei palauteta oppijan tietoja lainkaan" in {
      val hetu = KoskiSpecificMockOppijat.kelaErityyppisiaOpiskeluoikeuksia.hetu.get

      KoskiApplicationForTests.cacheManager.invalidateAllCaches()
      MockYtrClient.setFailureHetu(hetu)

      postHetu(hetu) {
        verifyResponseStatus(500)
      }
    }
    "Jos YTR-rajapinta timeouttaa, ei palauteta oppijan tietoja lainkaan" in {
      val hetu = KoskiSpecificMockOppijat.kelaErityyppisiaOpiskeluoikeuksia.hetu.get

      KoskiApplicationForTests.cacheManager.invalidateAllCaches()
      MockYtrClient.setTimeoutHetu(hetu)

      postHetu(hetu) {
        verifyResponseStatus(500)
      }
    }
    "Palauttaa koulutusvientitiedon" in {
      postHetu(KoskiSpecificMockOppijat.amisKoulutusvienti.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        val lisätiedot = oppija.opiskeluoikeudet.head.lisätiedot.get.asInstanceOf[KelaAmmatillisenOpiskeluoikeudenLisätiedot]
        lisätiedot.koulutusvienti shouldBe Some(true)
      }
    }
    "Palauttaa tiedon siirtymisestä uusiin tutkinnon perusteisiin" in {
      val opiskeluoikeus = AmmatillinenOpiskeluoikeusTestData.katsotaanEronneeksiOpiskeluoikeus(stadinAmmattiopisto)
      setupOppijaWithOpiskeluoikeus(
        opiskeluoikeus.copy(lisätiedot = opiskeluoikeus.lisätiedot.map(_.copy(siirtynytUusiinTutkinnonPerusteisiin = Some(true)))),
        KoskiSpecificMockOppijat.eiKoskessa
      ) {
        verifyResponseStatusOk()
      }
      postHetu(KoskiSpecificMockOppijat.eiKoskessa.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        val lisätiedot = oppija.opiskeluoikeudet.head.lisätiedot.get.asInstanceOf[KelaAmmatillisenOpiskeluoikeudenLisätiedot]
        lisätiedot.siirtynytUusiinTutkinnonPerusteisiin shouldBe Some(true)
      }
    }
    "Palauttaa näytön arviointipäivän" in {
      postHetu(KoskiSpecificMockOppijat.ammatillisenOsittainenRapsa.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        val suoritus = oppija.opiskeluoikeudet.head.suoritukset.head.asInstanceOf[KelaAmmatillinenPäätasonSuoritus]
        val näyttöjenArviointipäivät = suoritus.osasuoritukset.get.flatMap(_.näyttö).map(_.arviointi.map(_.päivä))
        näyttöjenArviointipäivät shouldBe List(Some(LocalDate.of(2014, 10, 20)))
      }
    }
    "Palauttaa IB:n predicted grade -arvioinnin" in {
      postHetu(KoskiSpecificMockOppijat.ibPredicted.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        val suoritus = oppija.opiskeluoikeudet.head.suoritukset
          .collect { case s: KelaIBPäätasonSuoritus if s.koulutusmoduuli.tunniste.koodiarvo == "301102" => s }
          .head
        val osasuoritus = suoritus.osasuoritukset.get.head.asInstanceOf[KelaIBOppiaineenSuoritus]
        osasuoritus.predictedArviointi.get.head.päivä shouldBe Some(LocalDate.of(2016, 6, 4))
      }
    }
    "Palauttaa IB:n extendEssayn koulutusmoduulissa oppiaineen tiedot" in {
      postHetu(KoskiSpecificMockOppijat.ibFinal.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        val suoritus = oppija.opiskeluoikeudet.head.suoritukset
          .collect { case s: KelaIBPäätasonSuoritus if s.tyyppi.koodiarvo == "ibtutkinto" => s }
          .head
        val actualOppiaine =
          suoritus.extendedEssay.map(_.koulutusmoduuli).map(_.aine).get

        val expectedOppiaine =
          ExamplesIB.opiskeluoikeus.suoritukset.collectFirst { case s: schema.IBTutkinnonSuoritus => s}.map(_.extendedEssay).get.map(_.koulutusmoduuli).map(_.aine).get
            .asInstanceOf[schema.IBOppiaineLanguage]

        actualOppiaine.tunniste.koodiarvo should equal(expectedOppiaine.tunniste.koodiarvo)
        actualOppiaine.kieli.map(_.koodiarvo) should equal(Some(expectedOppiaine.kieli.koodiarvo))
      }
    }
    "Palauttaa IB-tutkinnon suorituksen osasuoritukset mukaanlukien core-osasuoritukset" in {
      setupOppijaWithOpiskeluoikeus(ExamplesIB.ibTutkinnonOpiskeluoikeusDPCoreOsasuorituksilla, KoskiSpecificMockOppijat.eiKoskessa) {
        verifyResponseStatusOk()
      }

      postHetu(KoskiSpecificMockOppijat.eiKoskessa.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        val suoritus = oppija.opiskeluoikeudet.head.suoritukset
          .collect { case s: KelaIBPäätasonSuoritus if s.tyyppi.koodiarvo == "ibtutkinto" => s }
          .head
        val osasuoritukset = suoritus.osasuoritukset.getOrElse(List.empty)
        val aliosasuoritukset = osasuoritukset.flatMap(_.osasuoritukset).flatten

        osasuoritukset.length shouldBe 4
        aliosasuoritukset.length shouldBe 5

        val cas = osasuoritukset.find(_.koulutusmoduuli.tunniste.koodiarvo == "CAS")
        cas.isDefined shouldBe true
        cas.get.koulutusmoduuli.laajuus.get.arvo shouldBe 1
        cas.get.koulutusmoduuli.pakollinen shouldBe Some(true)
        cas.get.arviointi.get.head.arvosana shouldBe None
        cas.get.arviointi.get.head.hyväksytty shouldBe Some(true)
        cas.get.osasuoritukset.get.head.arviointi.get.head.arvosana shouldBe None
        cas.get.osasuoritukset.get.head.arviointi.get.head.hyväksytty shouldBe Some(true)

        val ee = osasuoritukset.find(_.koulutusmoduuli.tunniste.koodiarvo == "EE")
        ee.isDefined shouldBe true
        ee.get.koulutusmoduuli.pakollinen shouldBe Some(true)
        ee.get.koulutusmoduuli.aine.get.tunniste.koodiarvo shouldBe "BIO"
        ee.get.koulutusmoduuli.aine.get.ryhmä.koodiarvo shouldBe "4"
        ee.get.koulutusmoduuli.aine.get.laajuus.get.arvo shouldBe 1
        ee.get.arviointi shouldBe None

        val tok = osasuoritukset.find(_.koulutusmoduuli.tunniste.koodiarvo == "TOK")
        tok.isDefined shouldBe true
        tok.get.koulutusmoduuli.laajuus.get.arvo shouldBe 1
        tok.get.koulutusmoduuli.pakollinen shouldBe Some(true)
      }
    }
    "Palauttaa Pre-IB 2015 suorituksen osasuoritukset" in {
      postHetu(KoskiSpecificMockOppijat.ibFinal.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        val suoritus = oppija.opiskeluoikeudet.head.suoritukset
          .collect { case s: KelaIBPäätasonSuoritus if s.koulutusmoduuli.tunniste.koodiarvo == "preiboppimaara" => s }
          .head
        val osasuoritukset = suoritus.osasuoritukset.getOrElse(List.empty)
        val aliosasuoritukset = osasuoritukset.flatMap(_.osasuoritukset).flatten

        osasuoritukset.length shouldBe 21
        aliosasuoritukset.length shouldBe 32
        aliosasuoritukset.exists(_.suoritettuLukiodiplomina.contains(true)) shouldBe true
      }
    }
    "Palauttaa Pre-IB 2019 suorituksen osasuoritukset" in {
      postHetu(KoskiSpecificMockOppijat.ibPreIB2019.hetu.get) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[KelaOppija](body)
        val suoritus = oppija.opiskeluoikeudet.head.suoritukset
          .collect { case s: KelaIBPäätasonSuoritus if s.koulutusmoduuli.tunniste.koodiarvo == "preiboppimaara2019" => s }
          .head
        val osasuoritukset = suoritus.osasuoritukset.getOrElse(List.empty)
        val aliosasuoritukset = osasuoritukset.flatMap(_.osasuoritukset).flatten

        osasuoritukset.length shouldBe 12
        aliosasuoritukset.length shouldBe 19
      }
    }
  }

  "Usean oppijan rajapinta" - {
    "Voidaan hakea usea oppija, jos jollain oppijalla ei löydy Kosken kantaan tallennettuja opintoja tai hetu on epävalidi, se puuttuu vastauksesta" in {
      val epävalidiHetu = "230305A015A"
      val hetut = List(
        KoskiSpecificMockOppijat.amis,
        KoskiSpecificMockOppijat.ibFinal,
        KoskiSpecificMockOppijat.koululainen,
        KoskiSpecificMockOppijat.ylioppilas
      ).map(_.hetu.get) ++ List(epävalidiHetu)

      postHetut(hetut) {
        verifyResponseStatusOk()
        val response = JsonSerializer.parse[List[KelaOppija]](body)
        response.map(_.henkilö.hetu.get).sorted should equal(hetut.sorted.filterNot(List(KoskiSpecificMockOppijat.ylioppilas.hetu.get, epävalidiHetu).contains))
      }
    }
    "Luo AuditLogin" in {
      AuditLogTester.clearMessages()
      postHetut(List(KoskiSpecificMockOppijat.amis.hetu.get)) {
        verifyResponseStatusOk()
        AuditLogTester.verifyLastAuditLogMessageForOperation(Map("operation" -> "OPISKELUOIKEUS_KATSOMINEN", "target" -> Map("oppijaHenkiloOid" -> KoskiSpecificMockOppijat.amis.oid)))
      }
    }
    "Ei luo AuditLogia jos hetulla löytyvä oppija puuttuu vastauksesta" in {
      AuditLogTester.clearMessages()
      postHetut(List(KoskiSpecificMockOppijat.korkeakoululainen.hetu.get)) {
        verifyResponseStatusOk()
        AuditLogTester.getLogMessages.length should equal(0)
      }
    }
    "Sallitaan 1000 hetua" in {
      val hetut = List.fill(1000)(KoskiSpecificMockOppijat.amis.hetu.get)
      postHetut(hetut) {
        verifyResponseStatusOk()
      }
    }
    "Ei sallita yli 1000 hetua" in {
      val hetut = List.fill(1001)(KoskiSpecificMockOppijat.amis.hetu.get)
      postHetut(hetut) {
        verifyResponseStatus(400, KoskiErrorCategory.badRequest("Liian monta hetua, enintään 1000 sallittu"))
      }
    }
    "Palauttaa TUVA opiskeluoikeuden tiedot" in {
      postHetut(List(KoskiSpecificMockOppijat.tuvaPerus.hetu.get)) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[List[KelaOppija]](body).head
        oppija.opiskeluoikeudet.length should be(1)

        val tuvaOpiskeluoikeus = oppija.opiskeluoikeudet.last match {
          case x: KelaTutkintokoulutukseenValmentavanOpiskeluoikeus => x
        }
        tuvaOpiskeluoikeus.oppilaitos.get.oid shouldBe "1.2.246.562.10.52251087186"
        tuvaOpiskeluoikeus.koulutustoimija.get.oid shouldBe "1.2.246.562.10.346830761110"
        tuvaOpiskeluoikeus.järjestämislupa.koodiarvo shouldBe "perusopetus"
        tuvaOpiskeluoikeus.tila.opiskeluoikeusjaksot.last.tila.koodiarvo shouldBe "lasna"
        tuvaOpiskeluoikeus.suoritukset.length shouldBe 1
        tuvaOpiskeluoikeus.suoritukset.head.koulutusmoduuli.tunniste.koodiarvo shouldBe "999908"
        tuvaOpiskeluoikeus.suoritukset.head.koulutusmoduuli.perusteenDiaarinumero.get shouldBe "OPH-1488-2021"
        tuvaOpiskeluoikeus.suoritukset.head.koulutusmoduuli.laajuus shouldBe None
        tuvaOpiskeluoikeus.suoritukset.head.osasuoritukset.get.length shouldBe 3
      }
    }
    "Palauttaa rikkinäisen opiskeluoikeuden" in {
      postHetut(List(KoskiSpecificMockOppijat.kelaRikkinäinenOpiskeluoikeus.hetu.get)) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[List[KelaOppija]](body).head
        oppija.opiskeluoikeudet.length should be(1)

        val opiskeluoikeus = oppija.opiskeluoikeudet.last match {
          case x: KelaAmmatillinenOpiskeluoikeus => x
        }
        opiskeluoikeus.lisätiedot.get.majoitus.get.head shouldBe KelaAikajakso(
          alku = LocalDate.of(2022, 1, 1),
          loppu = Some(LocalDate.of(2020, 12, 31))
        )
        opiskeluoikeus.suoritukset.head.suoritustapa.get.koodiarvo shouldBe "rikkinäinenKoodi"
        opiskeluoikeus.suoritukset.head.osasuoritukset.get.head.lisätiedot.get.size shouldBe 1
        opiskeluoikeus.suoritukset.head.osasuoritukset.get.head.lisätiedot.get.head.tunniste.koodiarvo shouldBe "mukautettu"
      }
    }
  }

  "Kelan käyttöoikeudet" - {
    "Suppeilla Kelan käyttöoikeuksilla ei näe kaikkia lisätietoja" in {
      postHetu(KoskiSpecificMockOppijat.amis.hetu.get, useSuppeatOikeudet = true) {
        verifyResponseStatusOk()
        val opiskeluoikeudet = JsonSerializer.parse[KelaOppija](body).opiskeluoikeudet
        val lisatiedot = opiskeluoikeudet.head.lisätiedot.get match {
          case l: KelaAmmatillisenOpiskeluoikeudenLisätiedot => l
        }

        lisatiedot.hojks should equal(None)

        opiskeluoikeudet.length should be(1)
      }
    }
    "Suppeilla Kelan käyttöoikeuksilla ei näe kaikkia lisätietoja historian kautta" in {
      val ooOid = lastOpiskeluoikeusByHetu(KoskiSpecificMockOppijat.amis).oid.get

      val ooVersio = getOpiskeluoikeudenVersio(ooOid, 1, useSuppeatOikeudet = true) {
        verifyResponseStatusOk()
        JsonSerializer.parse[KelaOppija](body)
      }

      val lisatiedot = ooVersio.opiskeluoikeudet.head.lisätiedot.get match {
        case l: KelaAmmatillisenOpiskeluoikeudenLisätiedot => l
      }

      lisatiedot.hojks should equal(None)

      ooVersio.opiskeluoikeudet.length should be(1)
    }

    "Laajoilla Kelan käyttöoikeuksilla näkee kaikki KelaSchema:n lisätiedot" in {
      postHetu(KoskiSpecificMockOppijat.amis.hetu.get) {
        verifyResponseStatusOk()
        val opiskeluoikeudet = JsonSerializer.parse[KelaOppija](body).opiskeluoikeudet
        val lisatiedot = opiskeluoikeudet.head.lisätiedot.get match {
          case l: KelaAmmatillisenOpiskeluoikeudenLisätiedot => l
        }

        lisatiedot.hojks shouldBe(defined)

        opiskeluoikeudet.length should be(1)
      }
    }
    "Osasuorituksen yksilöllistetty oppimäärä" - {
      def verify(useSuppeatOikeudet: Boolean, yksilöllistettyOppimääräShouldShow: Boolean): Unit = {
        postHetu(KoskiSpecificMockOppijat.koululainen.hetu.get, useSuppeatOikeudet = useSuppeatOikeudet) {
          verifyResponseStatusOk()
          val opiskeluoikeudet = JsonSerializer.parse[KelaOppija](body).opiskeluoikeudet
          val osasuoritukset = opiskeluoikeudet.flatMap(_.suoritukset.flatMap(_.osasuoritukset)).flatten.flatMap {
            case os: KelaYksilöllistettyOppimäärä => Some(os)
            case _ => None
          }
          osasuoritukset.exists(_.yksilöllistettyOppimäärä.isDefined) shouldBe(yksilöllistettyOppimääräShouldShow)
        }
      }
      "Näkyy laajoilla käyttöoikeuksilla" in {
        verify(useSuppeatOikeudet = false, yksilöllistettyOppimääräShouldShow = true)
      }
      "Ei näy suppeilla käyttöoikeuksilla" in {
        verify(useSuppeatOikeudet = true, yksilöllistettyOppimääräShouldShow = false)
      }
    }
    "Osasuoritusten lisätiedot" - {
      "Ei näy suppeilla käyttöoikeuksilla" in {
        postHetu(KoskiSpecificMockOppijat.ammattilainen.hetu.get, useSuppeatOikeudet = true) {
          verifyResponseStatusOk()
          val opiskeluoikeudet = JsonSerializer.parse[KelaOppija](body).opiskeluoikeudet
          val osasuoritukset = opiskeluoikeudet.flatMap(_.suoritukset.flatMap(_.osasuoritukset)).flatten.map{
            case os: KelaAmmatillinenOsasuoritus => os
          }
          osasuoritukset.exists(_.lisätiedot.isDefined) shouldBe(false)
        }
      }
      "Näkyy laajoilla käyttöoikeuksilla vain jos lisätietojen tunnisteen koodiarvo on 'mukautettu'" in {
        postHetu(KoskiSpecificMockOppijat.ammattilainen.hetu.get) {
          verifyResponseStatusOk()
          val opiskeluoikeudet = JsonSerializer.parse[KelaOppija](body).opiskeluoikeudet
          val osasuoritukset = opiskeluoikeudet.flatMap(_.suoritukset.flatMap(_.osasuoritukset)).flatten.map{
            case os: KelaAmmatillinenOsasuoritus => os
          }
          osasuoritukset.flatMap(_.lisätiedot).flatten.map(_.tunniste.koodiarvo) should equal(List("mukautettu"))
        }
      }
    }
  }

  "Vapaan sivistystyön opiskeluoikeuksista ei välitetä vapaatavoitteisin koulutuksen suorituksia" in {
    postHetu(KoskiSpecificMockOppijat.vapaaSivistystyöVapaatavoitteinenKoulutus.hetu.get) {
      verifyResponseStatus(404, KoskiErrorCategory.notFound.oppijaaEiLöydyTaiEiOikeuksia("Oppijaa (hetu) ei löydy tai käyttäjällä ei ole oikeuksia tietojen katseluun."))
    }
  }

  private def arvosanaanViittaavatKentät(json: JValue): List[String] = {
    def kentät(j: JValue): List[String] = j match {
      case JObject(fields) => fields.flatMap { case (nimi, arvo) => nimi :: kentät(arvo) }
      case JArray(alkiot) => alkiot.flatMap(kentät)
      case _ => Nil
    }
    kentät(json).filter { nimi =>
      val n = nimi.toLowerCase
      n.contains("arvosana") || n.contains("taitotaso")
    }.distinct
  }

  "Arvosanadataa sisältäviltä vaikuttavia kenttiä ei palauteta" in {
    var iteraatioLkm = 0

    val kaikkiHetut: Seq[String] = KoskiSpecificMockOppijat.defaultOppijat
      .map(_.henkilö.hetu)
      .filterNot(_.isEmpty)
      .map(_.get)
      .toSet
      .toSeq

    kaikkiHetut
      .foreach(hetu => {
        postHetu(hetu) {
          if (response.status == 200) {
            val oppija = JsonSerializer.parse[KelaOppija](body)
            withClue(s"${hetu} ${oppija.henkilö.sukunimi} ${oppija.henkilö.etunimet} ${oppija.opiskeluoikeudet.map(_.tyyppi.koodiarvo).mkString(",")}") {
              iteraatioLkm = iteraatioLkm + 1
              arvosanaanViittaavatKentät(JsonMethods.parse(body)) should be(empty)
            }
          }
        }
      })

    iteraatioLkm should be > (120)
  }

  "Opiskeluoikeushistoria" - {
    lazy val historiaFixture = new {
      resetFixtures()

      val opiskeluoikeus = lastOpiskeluoikeusByHetu(KoskiSpecificMockOppijat.amis)

      luoVersiohistoriaanRivi(KoskiSpecificMockOppijat.amis, opiskeluoikeus.asInstanceOf[schema.AmmatillinenOpiskeluoikeus])

      val slaveOppijanOpiskeluoikeus = lastOpiskeluoikeusByHetu(KoskiSpecificMockOppijat.slave.henkilö)

      val mitätöitäväOo = putAndGetOpiskeluoikeus(ExamplesPerusopetus.ysinOpiskeluoikeusKesken, KoskiSpecificMockOppijat.tyhjä)
    }

    "Luovutuspalvelu-API" - {

      "Opiskeluoikeuden versiohistorian haku tuottaa AuditLogin" in {

        AuditLogTester.clearMessages()

        getVersiohistoria(historiaFixture.opiskeluoikeus.oid.get) {
          verifyResponseStatusOk()
          val history = JsonSerializer.parse[List[KelaOpiskeluoikeusHistoryPatch]](body)

          history.length should equal(2)
          AuditLogTester.verifyLastAuditLogMessageForOperation(Map("operation" -> "MUUTOSHISTORIA_KATSOMINEN", "target" -> Map("opiskeluoikeusOid" -> historiaFixture.opiskeluoikeus.oid.get)))
        }
      }

      "Tietyn version haku opiskeluoikeudesta tuottaa AuditLogin" in {
        AuditLogTester.clearMessages()

        getOpiskeluoikeudenVersio(historiaFixture.opiskeluoikeus.oid.get, 1) {
          verifyResponseStatusOk()
          val response = JsonSerializer.parse[KelaOppija](body)

          response.opiskeluoikeudet.headOption.flatMap(_.versionumero) should equal(Some(1))
          AuditLogTester.verifyLastAuditLogMessageForOperation(Map("operation" -> "OPISKELUOIKEUS_KATSOMINEN", "target" -> Map("oppijaHenkiloOid" -> KoskiSpecificMockOppijat.amis.oid)))
        }
      }

      "Timestampit ovat samat historialistauksessa ja opiskeluoikeudessa" in {
        val historia = getVersiohistoria(historiaFixture.opiskeluoikeus.oid.get) {
          verifyResponseStatusOk()
          JsonSerializer.parse[List[KelaOpiskeluoikeusHistoryPatch]](body)
        }

        val ooVersio = getOpiskeluoikeudenVersio(historiaFixture.opiskeluoikeus.oid.get, 1) {
          verifyResponseStatusOk()
          JsonSerializer.parse[KelaOppija](body)
        }

        ooVersio.opiskeluoikeudet(0).aikaleima should equal(Some(historia(0).aikaleima))
      }

      "Slave-oppijalle tallennetun opiskeluoikeuden versiohistoria voidaan hakea ja palautuu master-oppijan tietojen kanssa" in {
        val historia = getVersiohistoria(historiaFixture.slaveOppijanOpiskeluoikeus.oid.get) {
          verifyResponseStatusOk()
          JsonSerializer.parse[List[KelaOpiskeluoikeusHistoryPatch]](body)
        }

        val ooVersio = getOpiskeluoikeudenVersio(historiaFixture.slaveOppijanOpiskeluoikeus.oid.get, historia.last.versionumero) {
          verifyResponseStatusOk()
          JsonSerializer.parse[KelaOppija](body)
        }

        val masterOppija = KoskiSpecificMockOppijat.master

        val expectedHenkilo = KelaHenkilo(
          oid = masterOppija.oid,
          hetu = masterOppija.hetu,
          syntymäaika = masterOppija.syntymäaika,
          etunimet = masterOppija.etunimet,
          sukunimi = masterOppija.sukunimi,
          kutsumanimi = masterOppija.kutsumanimi
        )

        ooVersio.henkilö should equal(expectedHenkilo)
      }

      "Ei palauta mitätöidyn opiskeluoikeuden tietoja" in {
        getVersiohistoria(historiaFixture.mitätöitäväOo.oid.get) {
          verifyResponseStatusOk()
        }

        getOpiskeluoikeudenVersio(historiaFixture.mitätöitäväOo.oid.get, 1) {
          verifyResponseStatusOk()
        }

        val mitätöitynä = historiaFixture.mitätöitäväOo.copy(tila =
          historiaFixture.mitätöitäväOo.tila.copy(opiskeluoikeusjaksot =
            historiaFixture.mitätöitäväOo.tila.opiskeluoikeusjaksot :+ schema.NuortenPerusopetuksenOpiskeluoikeusjakso(alku = LocalDate.now, opiskeluoikeusMitätöity)
          )
        )

        putOpiskeluoikeus(mitätöitynä, KoskiSpecificMockOppijat.tyhjä) {
          verifyResponseStatusOk()
        }

        getVersiohistoria(historiaFixture.mitätöitäväOo.oid.get) {
          verifyResponseStatus(404, Nil)
        }

        getOpiskeluoikeudenVersio(historiaFixture.mitätöitäväOo.oid.get, 1) {
          verifyResponseStatus(404, Nil)
        }
       }

      "Ei palauta versiohistoriaa opiskeluoikeudesta, jonka tyyppi ei kuulu Kela-skeemaan" in {
        val taiteenPerusopetus = lastOpiskeluoikeusByHetu(KoskiSpecificMockOppijat.taiteenPerusopetusAloitettu)

        getVersiohistoria(taiteenPerusopetus.oid.get) {
          verifyResponseStatus(404, Nil)
        }
      }

      "Jos opiskeluoikeus voidaan hakea hetulla, saadaan sama opiskeluoikeus myös historian kautta" in {
        var iteraatioLkm = 0

        val kaikkiHetut: Seq[String] = KoskiSpecificMockOppijat.defaultOppijat
          .map(_.henkilö.hetu)
          .filterNot(_.isEmpty)
          .map(_.get)
          .toSet
          .toSeq

        kaikkiHetut
          .foreach(hetu => {
            withClue(s"${hetu}") {
              val oppija = postHetu(hetu) {
                if (response.status == 200) {
                  Some(JsonSerializer.parse[KelaOppija](body))
                } else {
                  None
                }
              }

              oppija.map(_.opiskeluoikeudet.filterNot(_.oid.isEmpty).map(oo => {
                val oppijaHistorianKautta = getOpiskeluoikeudenVersio(oo.oid.get, oo.versionumero.get) {
                  verifyResponseStatusOk()
                  JsonSerializer.parse[KelaOppija](body)
                }

                val ooHistorianKautta = oppijaHistorianKautta.opiskeluoikeudet(0)

                ooHistorianKautta should equal(oo)

                iteraatioLkm = iteraatioLkm + 1
              }))
            }
          })

        iteraatioLkm should be >(130)
      }

      "Jos opiskeluoikeuden historia voidaan hakea, saadaan sama opiskeluoikeus haettua myös Kelan oppija-API:lla" in {
        var iteraatioLkm = 0
        koskeenTallennetutOppijat
          .foreach(oppija => {
            val henkilö = oppija.henkilö.asInstanceOf[schema.Henkilötiedot]

            oppija.opiskeluoikeudet.filter(_.oid.isDefined).foreach(oo => {
              val henkilöTunniste = henkilö.hetu.getOrElse(henkilö.sukunimi + henkilö.etunimet)
              val ooOid = oo.oid.get
              val ooVersio = oo.versionumero.get
              val ooTunniste = oo.tyyppi.koodiarvo + " - " + ooOid

              withClue(s"${henkilöTunniste} - ${ooTunniste}") {
                val maybeOppijaHistorianKautta = getOpiskeluoikeudenVersio(oo.oid.get, ooVersio) {
                  if (response.status == 200) {
                    Some(JsonSerializer.parse[KelaOppija](body))
                  } else {
                    None
                  }
                }

                maybeOppijaHistorianKautta match {
                  case Some(oppijaHistorianKautta) => {
                    // Kela-API:n kautta pystyy hakemaan vain hetullisia oppijoita, joten historiankaan kautta ei muun pitäisi onnistua
                    oppijaHistorianKautta.henkilö.hetu.isDefined should be(true)

                    val ooHistorianKautta = oppijaHistorianKautta.opiskeluoikeudet(0)

                    val oo = postHetu(oppijaHistorianKautta.henkilö.hetu.get) {
                      verifyResponseStatusOk()
                      JsonSerializer.parse[KelaOppija](body)
                    }
                      .opiskeluoikeudet
                      .find(_.oid == ooHistorianKautta.oid)
                      .get

                    oo should equal(ooHistorianKautta)

                    iteraatioLkm = iteraatioLkm + 1
                  }
                  case _ =>
                }
              }
            })
          })

        iteraatioLkm should be >(130)
      }
    }
  }

  "Hetu ei päädy lokiin" in {
    AccessLogTester.clearMessages()
    val maskedHetu = "******-****"
    getHetu(KoskiSpecificMockOppijat.amis.hetu.get) {
      verifyResponseStatusOk()
      AccessLogTester.getLatestMatchingAccessLog("/koski/kela") should include(maskedHetu)
    }
  }

  "Palauttaa muun kuin säännellyn koulutuksen opiskeluoikeuden" in {
    postHetu(KoskiSpecificMockOppijat.jotpaMuuKuinSäänneltySuoritettu.hetu.get) {
      verifyResponseStatusOk()

      val oppija = JsonSerializer.parse[KelaOppija](body)
      oppija.opiskeluoikeudet.length should be(1)

      val muksOpiskeluoikeus = oppija.opiskeluoikeudet.last match {
        case x: KelaMUKSOpiskeluoikeus => x
      }

      muksOpiskeluoikeus.oppilaitos.get.oid shouldBe MuuKuinSäänneltyKoulutusToimija.oppilaitos
      muksOpiskeluoikeus.koulutustoimija.get.oid shouldBe MuuKuinSäänneltyKoulutusToimija.koulutustoimija
      muksOpiskeluoikeus.tila.opiskeluoikeusjaksot.last.tila.koodiarvo shouldBe "hyvaksytystisuoritettu"
      muksOpiskeluoikeus.suoritukset.length shouldBe 1

      val päätasonSuoritus = muksOpiskeluoikeus.suoritukset.head
      päätasonSuoritus.koulutusmoduuli.tunniste.koodiarvo shouldBe "999951"
      päätasonSuoritus.koulutusmoduuli.opintokokonaisuus.koodiarvo shouldBe "1138"
      päätasonSuoritus.koulutusmoduuli.opintokokonaisuus.nimi shouldBe Some(schema.Finnish("Kuvallisen ilmaisun perusteet ja välineet"))

      päätasonSuoritus.arviointi.foreach(_.foreach(a => {
        a.arvosana should be (None)
        a.hyväksytty should be (Some(true))
      }))

      päätasonSuoritus.osasuoritukset shouldNot be(None)
      päätasonSuoritus.osasuoritukset.get.length shouldBe 3

      val osasuoritusMaalaus = päätasonSuoritus.osasuoritukset.get.find(_.koulutusmoduuli.tunniste.koodiarvo == "Maalaus").get
      osasuoritusMaalaus.koulutusmoduuli.tunniste.nimi shouldBe Some(finnish("Maalaus"))
      osasuoritusMaalaus.arviointi.foreach(_.foreach(a => {
        a.arvosana should be (None)
        a.hyväksytty should be (Some(true))
      }))

      val osasuoritusGrafiikka = päätasonSuoritus.osasuoritukset.get.find(_.koulutusmoduuli.tunniste.koodiarvo == "Grafiikka").get
      osasuoritusGrafiikka.koulutusmoduuli.tunniste.nimi shouldBe Some(finnish("Grafiikka"))
      osasuoritusGrafiikka.arviointi.foreach(_.foreach(a => {
        a.arvosana should be (None)
        a.hyväksytty should be (Some(true))
      }))

      val osasuoritusValokuvaus = päätasonSuoritus.osasuoritukset.get.find(_.koulutusmoduuli.tunniste.koodiarvo == "Valokuvaus").get
      osasuoritusValokuvaus.koulutusmoduuli.tunniste.nimi shouldBe Some(finnish("Valokuvaus"))
      osasuoritusValokuvaus.arviointi.foreach(_.foreach(a => {
        a.arvosana should be (None)
        a.hyväksytty should be (Some(false))
      }))
    }
  }

  "Palauttaa European School of Helsinki -opiskeluoikeuden" in {
    postHetu(KoskiSpecificMockOppijat.europeanSchoolOfHelsinki.hetu.get) {
      val oppija = JsonSerializer.parse[KelaOppija](body)
      val eshOpiskeluoikeus = oppija.opiskeluoikeudet.collectFirst { case x: KelaESHOpiskeluoikeus => x }.get

      eshOpiskeluoikeus.oppilaitos.get.oid shouldBe EuropeanSchoolOfHelsinki.oppilaitos
      eshOpiskeluoikeus.koulutustoimija.get.oid shouldBe EuropeanSchoolOfHelsinki.koulutustoimija

      val s5 = eshOpiskeluoikeus.suoritukset.collectFirst {
        case s: KelaESHSecondaryLowerVuosiluokanSuoritus if s.koulutusmoduuli.tunniste.koodiarvo == "S5" => s
      }
      s5 shouldNot be(None)
      s5.get.osasuoritukset.get.length shouldBe EuropeanSchoolOfHelsinkiExampleData.secondaryLowerSuoritus45("S5", LocalDate.now(), false).osasuoritukset.get.length

      val s6 = eshOpiskeluoikeus.suoritukset.collectFirst {
        case s: KelaESHSecondaryUpperVuosiluokanSuoritus if s.koulutusmoduuli.tunniste.koodiarvo == "S6" => s
      }
      s6 shouldNot be(None)
      s6.get.osasuoritukset.get.length shouldBe EuropeanSchoolOfHelsinkiExampleData.secondaryUpperSuoritusS6("S6", LocalDate.now(), false).osasuoritukset.get.length

      val s7 = eshOpiskeluoikeus.suoritukset.collectFirst {
        case s: KelaESHSecondaryUpperVuosiluokanSuoritus if s.koulutusmoduuli.tunniste.koodiarvo == "S7" => s
      }
      s7 shouldNot be(None)
      val expectedS7Osasuoritukset = EuropeanSchoolOfHelsinkiExampleData.secondaryUpperSuoritusS7("S7", LocalDate.now(), false).osasuoritukset.get
      s7.get.osasuoritukset.get.length shouldBe expectedS7Osasuoritukset.length
      expectedS7Osasuoritukset.zip(s7.get.osasuoritukset.get).foreach {
        case (expected :schema.SecondaryUpperOppiaineenSuoritus, actual: KelaESHSecondaryUpperOppiaineenSuoritusS7) =>
          actual.tyyppi shouldBe expected.tyyppi
          expected.osasuoritukset.fold({ actual.osasuoritukset shouldBe None; () }) { osasuoritukset =>
            osasuoritukset.length shouldBe actual.osasuoritukset.get.length
            osasuoritukset.zip(actual.osasuoritukset.get).foreach {
              case (expectedOsasuoritukset, actualOsasuoritukset) => expectedOsasuoritukset.tyyppi shouldBe actualOsasuoritukset.tyyppi
            }
          }
        case (_, actual) => throw new Error(s"Unexpected type: $actual")
      }

      s5.foreach(_.osasuoritukset.foreach(_.foreach(os =>{
        os.arviointi.foreach(_.foreach(a => {
          a.arvosana should be (None)
          a.hyväksytty.isDefined should be (true)
        }))
      })))

      s6.foreach(_.osasuoritukset.foreach(_.foreach(os => {
        os.asInstanceOf[KelaESHSecondaryUpperOppiaineenSuoritusS6].arviointi.foreach(_.foreach(a => {
          a.arvosana should be(None)
          a.hyväksytty.isDefined should be(true)
        }))
      })))

      s7.foreach(_.osasuoritukset.foreach(_.foreach(os => {
        os.asInstanceOf[KelaESHSecondaryUpperOppiaineenSuoritusS7].arviointi.foreach(_.foreach(a => {
          a.arvosana should be(None)
          a.hyväksytty.isDefined should be(true)
        }))
        os.asInstanceOf[KelaESHSecondaryUpperOppiaineenSuoritusS7].osasuoritukset.foreach(_.foreach(_.arviointi.foreach(_.foreach( a => {
          a.arvosana should be(None)
          a.hyväksytty.isDefined should be(true)
        }))))
      })))


    }
  }

  "Palauttaa muun vapaan sivistystyön koulutuksen kuin KOTO 2022 opiskeuoikeuden" in {
    postHetu(KoskiSpecificMockOppijat.vapaaSivistystyöOppivelvollinen.hetu.get) {
      verifyResponseStatusOk()
      val oppija = JsonSerializer.parse[KelaOppija](body)
      oppija.opiskeluoikeudet.length should be(1)
    }
  }

  "Palauttaa VST KOTO 2022 opiskeluoikeus" in {
    postHetu(KoskiSpecificMockOppijat.vstKoto2022Suorittanut.hetu.get) {
      verifyResponseStatusOk()

      val oppija = JsonSerializer.parse[KelaOppija](body)
      oppija.opiskeluoikeudet.length shouldBe 1

      val opiskeluoikeus = oppija.opiskeluoikeudet.last match { case x: KelaVapaanSivistystyönOpiskeluoikeus => x }

      opiskeluoikeus.suoritukset.length shouldBe 1
      val päätasonSuoritus = opiskeluoikeus.suoritukset.head match { case x: KelaVSTKOTO2022Suoritus => x }

      päätasonSuoritus.osasuoritukset shouldNot be(None)

      val expectedOsasuoritukset = ExamplesVapaaSivistystyöKotoutuskoulutus2022.PäätasonSuoritus.suoritettu.osasuoritukset.get
      päätasonSuoritus.osasuoritukset.get.length shouldBe expectedOsasuoritukset.length
      päätasonSuoritus.osasuoritukset.get.zip(expectedOsasuoritukset).foreach {
        case (actualOsasuoritus, expectedOsasuoritus) =>
          actualOsasuoritus.tyyppi shouldBe expectedOsasuoritus.tyyppi
          actualOsasuoritus.osasuoritukset.foreach(_.foreach { osasuoritus =>
            osasuoritus.arviointi.foreach(_.foreach { arviointi =>
              arviointi.arvosana shouldBe None
            })
          })
      }
    }
  }

  "Palauttaa lukio-opintoihin liittyvät rahoitustiedot, puhvit yms, ilman tarkkoja arvosanoja" in {
    postHetu(KoskiSpecificMockOppijat.uusiLukio.hetu.get) {
      verifyResponseStatusOk()

      val oppija = JsonSerializer.parse[KelaOppija](body)
      oppija.opiskeluoikeudet.length should be(1)

      val lukioOpiskeluoikeus = oppija.opiskeluoikeudet.collectFirst {
        case x: KelaLukionOpiskeluoikeus => x
      }.head

      lukioOpiskeluoikeus.tila.opiskeluoikeusjaksot.length should be >(0)
      lukioOpiskeluoikeus.tila.opiskeluoikeusjaksot.foreach(jakso => {
        jakso.opintojenRahoitus should not be (None)
      })

      val päätasonSuoritus = lukioOpiskeluoikeus.suoritukset.head

      päätasonSuoritus.puhviKoe should not be (None)
      päätasonSuoritus.puhviKoe.get.arvosana should be (None)
      päätasonSuoritus.puhviKoe.get.päivä should not be (None)
      päätasonSuoritus.puhviKoe.get.hyväksytty.isDefined should be (true)
      päätasonSuoritus.omanÄidinkielenOpinnot should not be (None)
      päätasonSuoritus.omanÄidinkielenOpinnot.get.osasuoritukset should not be (None)
      päätasonSuoritus.omanÄidinkielenOpinnot.get.osasuoritukset.get.length should not equal(0)
      päätasonSuoritus.omanÄidinkielenOpinnot.get.osasuoritukset.get.foreach { osasuoritus =>
        osasuoritus.arviointi.foreach(_.foreach { arviointi =>
          arviointi.arvosana should be (None)
          arviointi.hyväksytty.isDefined should be (true)
        })}
      päätasonSuoritus.suullisenKielitaidonKokeet should not be (None)
      päätasonSuoritus.suullisenKielitaidonKokeet.get.length should not equal(0)
      päätasonSuoritus.suullisenKielitaidonKokeet.get.foreach { koe =>
        koe.arvosana should be (None)
        koe.hyväksytty.isDefined should be (true)
      }

    }
  }

  "Palauttaa rahoitustiedon international schoolin -tutkinnolle" in {
    postHetu(KoskiSpecificMockOppijat.internationalschool.hetu.get) {
      verifyResponseStatusOk()

      val oppija = JsonSerializer.parse[KelaOppija](body)
      oppija.opiskeluoikeudet.length should be(1)

      val internationalSchool = oppija.opiskeluoikeudet.collectFirst {
        case x: KelaInternationalSchoolOpiskeluoikeus => x
      }.get

      internationalSchool.tila.opiskeluoikeusjaksot.length should be > (0)
      internationalSchool.tila.opiskeluoikeusjaksot.exists(jakso => {
        jakso.opintojenRahoitus.isDefined
      }) should be (true)
    }
  }

  "Palauttaa rahoitustiedon IB -tutkinnolle" in {
    postHetu(KoskiSpecificMockOppijat.ibFinal.hetu.get) {
      verifyResponseStatusOk()

      val oppija = JsonSerializer.parse[KelaOppija](body)
      oppija.opiskeluoikeudet.length should be(1)

      val ibtutkinto = oppija.opiskeluoikeudet.collectFirst {
        case x: KelaIBOpiskeluoikeus => x
      }.get

      ibtutkinto.tila.opiskeluoikeusjaksot.length should be > (0)
      ibtutkinto.tila.opiskeluoikeusjaksot.exists(jakso => {
        jakso.opintojenRahoitus.isDefined
      }) should be(true)
    }
  }

  "Palauttaa perusopetuksen kentän omanÄidinkielenOpinnot" in {
    postHetu(KoskiSpecificMockOppijat.ysiluokkalainen.hetu.get) {
      verifyResponseStatusOk()

      val oppija = JsonSerializer.parse[KelaOppija](body)
      oppija.opiskeluoikeudet.length should be(1)

      val lukioOpiskeluoikeus = oppija.opiskeluoikeudet.collectFirst {
        case x: KelaPerusopetuksenOpiskeluoikeus => x
      }.head

      val pts = lukioOpiskeluoikeus.suoritukset.find(p => p.tyyppi.koodiarvo == "perusopetuksenoppimaara").get

      pts.omanÄidinkielenOpinnot should not be (None)
    }
  }

  "Palauttaa vst-jotpan opiskeluoikeuden" in {
    postHetu(KoskiSpecificMockOppijat.vstJotpaKeskenOppija.hetu.get) {
      verifyResponseStatusOk()

      val oppija = JsonSerializer.parse[KelaOppija](body)
      oppija.opiskeluoikeudet.length should be(1)

      val jotpaOpiskeluoikeus = oppija.opiskeluoikeudet.last match {
        case x: KelaVapaanSivistystyönOpiskeluoikeus => x
      }

      jotpaOpiskeluoikeus.suoritukset.length shouldBe 1
      jotpaOpiskeluoikeus.suoritukset.head.tyyppi.koodiarvo should be("vstjotpakoulutus")
    }
  }

  "Palauttaa EB-tutkinnon" in {
    postHetu(KoskiSpecificMockOppijat.europeanSchoolOfHelsinki.hetu.get) {
      verifyResponseStatusOk()

      val oppija = JsonSerializer.parse[KelaOppija](body)
      oppija.opiskeluoikeudet.length should be(2) // ESH & EB

      val ebTutkinnot = oppija.opiskeluoikeudet collect {
        case x: KelaEBOpiskeluoikeus => x
      }

      ebTutkinnot.length shouldBe 1
      val ebTutkinto = ebTutkinnot.head
      ebTutkinto.suoritukset.length shouldBe 1
      val suoritus = ebTutkinto.suoritukset.head
      suoritus.tyyppi.koodiarvo shouldBe "ebtutkinto"
      suoritus.osasuoritukset.get.length shouldBe 3
      suoritus.osasuoritukset.foreach(_.foreach(_.osasuoritukset.foreach(_.foreach(os => {
        os.arviointi.foreach(_.foreach(a => {
          a.arvosana should be (None)
          a.hyväksytty.isDefined should be (true)
        }))
      }))))
    }
  }

  "Palauttaa esiopetuksen opiskeluoikeuden" in {
    postHetu(KoskiSpecificMockOppijat.eskariAikaisillaLisätiedoilla.hetu.get) {
      verifyResponseStatusOk()

      val oppija = JsonSerializer.parse[KelaOppija](body)
      oppija.opiskeluoikeudet.length should be(1)

      val esiopetusOpiskeluoikeus = oppija.opiskeluoikeudet.head match {
        case x: KelaEsiopetuksenOpiskeluoikeus => x
      }

      esiopetusOpiskeluoikeus.tyyppi.koodiarvo shouldBe "esiopetus"
      esiopetusOpiskeluoikeus.suoritukset.length shouldBe 1
      esiopetusOpiskeluoikeus.suoritukset.head.tyyppi.koodiarvo shouldBe "esiopetuksensuoritus"
      esiopetusOpiskeluoikeus.suoritukset.head.koulutusmoduuli.tunniste.koodiarvo shouldBe "001101"

      esiopetusOpiskeluoikeus.lisätiedot shouldNot be(None)
      val lisätiedot = esiopetusOpiskeluoikeus.lisätiedot.get
      lisätiedot.varhennetunOppivelvollisuudenJaksot shouldNot be(None)
    }
  }

  "Palauttaa ammatillisen tutkinnon osan/osien suorituksen useasta tutkinnosta" in {
    postHetu(KoskiSpecificMockOppijat.osittainenAmmattitutkintoUseastaTutkinnostaValmis.hetu.get) {
      verifyResponseStatusOk()

      val oppija = JsonSerializer.parse[KelaOppija](body)
      val osittainenUseastaTutkinnostaOpiskeluoikeus = oppija.opiskeluoikeudet collect {
        case x: KelaAmmatillinenOpiskeluoikeus => x
      }
      osittainenUseastaTutkinnostaOpiskeluoikeus.length shouldBe 1
      osittainenUseastaTutkinnostaOpiskeluoikeus.head.suoritukset.length shouldBe 1
      val osittainenUseastaTutkinnostaSuoritus = osittainenUseastaTutkinnostaOpiskeluoikeus.head.suoritukset.head
      osittainenUseastaTutkinnostaOpiskeluoikeus.head.lisätiedot.get.majoitus.get.nonEmpty shouldBe true

      osittainenUseastaTutkinnostaSuoritus.koulutusmoduuli.tunniste.koodiarvo shouldBe "ammatillinentutkintoosittainenuseastatutkinnosta"
      osittainenUseastaTutkinnostaSuoritus.koulutusmoduuli.tunniste.koodistoUri shouldBe Some("suorituksentyyppi")
      osittainenUseastaTutkinnostaSuoritus.tyyppi.koodiarvo shouldBe "ammatillinentutkintoosittainen"
      osittainenUseastaTutkinnostaSuoritus.vahvistus.nonEmpty shouldBe true

      val tutkinnonOsat = osittainenUseastaTutkinnostaSuoritus.osasuoritukset.getOrElse(List.empty)
      tutkinnonOsat.length shouldBe 7
      tutkinnonOsat.flatMap(_.tutkinto).length shouldBe 7
      tutkinnonOsat.flatMap(_.tutkinto.flatMap(_.perusteenDiaarinumero)).length shouldBe 7
      tutkinnonOsat.flatMap(_.arviointi).flatten.length shouldBe 7
      tutkinnonOsat.flatMap(os => os.arviointi.getOrElse(List.empty)).foreach(a => {
        a.arvosana should be (None)
        a.hyväksytty.isDefined shouldBe true
      })

      val tutkinnonOsienOsaAlueet = tutkinnonOsat.flatMap(_.osasuoritukset.getOrElse(List.empty))
      tutkinnonOsienOsaAlueet.length shouldBe 15
      tutkinnonOsienOsaAlueet.flatMap(_.arviointi).flatten.length shouldBe 15
      tutkinnonOsienOsaAlueet.flatMap(os => os.arviointi.getOrElse(List.empty)).foreach(a => {
        a.arvosana should be (None)
        a.hyväksytty.isDefined shouldBe true
      })
    }
  }

  private def getHetu[A](hetu: String)(f: => A)= {
    authGet(s"kela/$hetu", MockUsers.kelaSuppeatOikeudet)(f)
  }

  private def postHetu[A](hetu: String, useSuppeatOikeudet: Boolean = false)(f: => A): A = {
    post(
      "api/luovutuspalvelu/kela/hetu",
      JsonSerializer.writeWithRoot(HetuRequest(hetu)),
      headers = (if (useSuppeatOikeudet) kelaSuppeatCertificateHeaders else kelaCertificateHeaders) ++ jsonContent
    )(f)
  }

  private def postHetut[A](hetut: List[String], useSuppeatOikeudet: Boolean = false)(f: => A): A = {
    post(
      "api/luovutuspalvelu/kela/hetut",
      JsonSerializer.writeWithRoot(KelaBulkRequest(hetut)),
      headers = (if (useSuppeatOikeudet) kelaSuppeatCertificateHeaders else kelaCertificateHeaders) ++ jsonContent
    )(f)
  }

  private def getVersiohistoria[A](opiskeluoikeudenOid: String)(f: => A): A = {
    get(s"api/luovutuspalvelu/kela/versiohistoria/$opiskeluoikeudenOid", headers = kelaCertificateHeaders)(f)
  }

  private def getOpiskeluoikeudenVersio[A](
    opiskeluoikeudenOid: String,
    versio: Int,
    useSuppeatOikeudet: Boolean = false
  )(f: => A): A = {
    get(s"api/luovutuspalvelu/kela/versiohistoria/$opiskeluoikeudenOid/$versio", headers = if (useSuppeatOikeudet) kelaSuppeatCertificateHeaders else kelaCertificateHeaders)(f)
  }

  private def luoVersiohistoriaanRivi(oppija: schema.Henkilö, opiskeluoikeus: schema.AmmatillinenOpiskeluoikeus): Unit = {
    createOrUpdate(oppija, opiskeluoikeus.copy(arvioituPäättymispäivä = Some(LocalDate.now)))
  }
}
