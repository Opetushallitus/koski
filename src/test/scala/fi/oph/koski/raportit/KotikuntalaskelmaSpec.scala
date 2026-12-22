package fi.oph.koski.raportit

import fi.oph.koski.api.misc.OpiskeluoikeusTestMethodsPerusopetus
import fi.oph.koski.documentation.ExampleData.{opiskeluoikeusEronnut, opiskeluoikeusLäsnä, suomenKieli, vahvistusPaikkakunnalla}
import fi.oph.koski.documentation.{ExamplesEsiopetus, PerusopetusExampleData}
import fi.oph.koski.documentation.YleissivistavakoulutusExampleData.{oppilaitos, päiväkotiTouhula}
import fi.oph.koski.henkilo.{KoskiSpecificMockOppijat, LaajatOppijaHenkilöTiedot}
import fi.oph.koski.koskiuser.{KoskiMockUser, MockUsers}
import fi.oph.koski.localization.LocalizationReader
import fi.oph.koski.organisaatio.MockOrganisaatiot.{aapajoenKoulu, helsinginKaupunki, jyväskylänNormaalikoulu}
import fi.oph.koski.raportointikanta.RaportointikantaTestMethods
import fi.oph.koski.schema._
import fi.oph.koski.{DirtiesFixtures, KoskiApplicationForTests}
import org.scalatest.BeforeAndAfterAll
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

import java.time.LocalDate
import java.time.LocalDate.{of => date}

class KotikuntalaskelmaSpec extends AnyFreeSpec with Matchers with RaportointikantaTestMethods with OpiskeluoikeusTestMethodsPerusopetus with BeforeAndAfterAll with DirtiesFixtures {
  private val raportointipäivä = date(2026, 9, 1)
  private val päiväkotiTouhulaNimi = "Päiväkoti Touhula"
  private val päiväkotiTouhulanJärjestäjä = "1.2.246.562.10.69417312936"

  override protected def alterFixture(): Unit = {
    reloadRaportointikanta()
  }

  private def session(user: KoskiMockUser) = user.toKoskiSpecificSession(application.käyttöoikeusRepository)

  private val application = KoskiApplicationForTests
  private val t = new LocalizationReader(KoskiApplicationForTests.koskiLocalizationRepository, "fi")

  private val kotikuntalaskelmaBuilder = Kotikuntalaskelma(application.raportointiDatabase.db)

  private lazy val aggregaattiRivit = kotikuntalaskelmaBuilder
    .build(Seq(aapajoenKoulu), raportointipäivä, t)(session(defaultUser))
    .rows.map(_.asInstanceOf[KotikuntalaskelmaRow])

  private lazy val oppijatRivit = kotikuntalaskelmaBuilder
    .buildOppijat(Seq(aapajoenKoulu), raportointipäivä, t)(session(defaultUser))
    .rows.map(_.asInstanceOf[KotikuntalaskelmaOppijaRow])

  private def uudetOppijatRivit = kotikuntalaskelmaBuilder
    .buildOppijat(Seq(aapajoenKoulu), raportointipäivä, t)(session(defaultUser))
    .rows.map(_.asInstanceOf[KotikuntalaskelmaOppijaRow])

  private def perusopetuksenOpiskeluoikeus(oppija: LaajatOppijaHenkilöTiedot): PerusopetuksenOpiskeluoikeus =
    getOpiskeluoikeudet(oppija.oid).collect { case oo: PerusopetuksenOpiskeluoikeus => oo }.head

  private def vuosiluokka(luokkaAste: Int, luokka: String, alkamispäivä: LocalDate, vahvistuspäivä: Option[LocalDate] = None) =
    PerusopetuksenVuosiluokanSuoritus(
      koulutusmoduuli = PerusopetuksenLuokkaAste(luokkaAste, PerusopetusExampleData.perusopetuksenDiaarinumero),
      luokka = luokka,
      toimipiste = oppilaitos(aapajoenKoulu),
      suorituskieli = suomenKieli,
      alkamispäivä = Some(alkamispäivä),
      vahvistus = vahvistuspäivä.flatMap(vahvistusPaikkakunnalla(_, oppilaitos(aapajoenKoulu))),
      osasuoritukset = vahvistuspäivä.map(_ => List(
        PerusopetusExampleData.suoritus(PerusopetusExampleData.oppiaine("HI", PerusopetusExampleData.vuosiviikkotuntia(2)))
          .copy(arviointi = PerusopetusExampleData.arviointi(8))
      ))
    )

  private def korvaaSuoritukset(oppija: LaajatOppijaHenkilöTiedot)(muutos: List[PerusopetuksenPäätasonSuoritus] => List[PerusopetuksenPäätasonSuoritus]): Unit = {
    val oo = perusopetuksenOpiskeluoikeus(oppija)
    putOppija(Oppija(oppija, List(oo.copy(suoritukset = muutos(oo.suoritukset))))) {
      verifyResponseStatusOk()
    }
    reloadRaportointikanta()
  }

  private def oppijanRivi(oppija: LaajatOppijaHenkilöTiedot): KotikuntalaskelmaOppijaRow =
    uudetOppijatRivit.find(_.oppijaNumero.contains(oppija.oid)).get

  "Kotikuntalaskelma" - {
    "Aggregaattivälilehti - eri-ikäiset ja eri kotikunnissa asuvat oppijat päätyvät oikeisiin ikäryhmä- ja kotikuntariveihin" in {
      val jyväskyläRivi = aggregaattiRivit.find(_.oppilaanKotikunta.contains("Jyväskylä"))
      jyväskyläRivi shouldBe defined
      jyväskyläRivi.get.kuusi should be >= 1
      jyväskyläRivi.get.kuusitoistaErityisenTuenPerusteella should be >= 1

      val helsinkiRivi = aggregaattiRivit.find(_.oppilaanKotikunta.contains("Helsinki"))
      helsinkiRivi shouldBe defined
      helsinkiRivi.get.seitsemänKaksitoista should be >= 1
      helsinkiRivi.get.kolmetoistaViisitoista should be >= 1
      helsinkiRivi.get.kuusitoistaEiErityisenTuenPerusteella should be >= 1

      jyväskyläRivi.get.kuusitoistaEiErityisenTuenPerusteella should be(0)
      helsinkiRivi.get.kuusitoistaErityisenTuenPerusteella should be(0)
    }

    "Aggregaattivälilehti - turvakiellon alaiset oppijat lasketaan todellisiin kotikuntiinsa" in {
      aggregaattiRivit.find(_.oppilaanKotikunta.contains("Helsinki")).get.seitsemänKaksitoista should be(2)
      aggregaattiRivit.find(_.oppilaanKotikunta.contains("Jyväskylä")).get.seitsemänKaksitoista should be(1)
    }

    "Aggregaattivälilehti - hetuttomat oppijat lasketaan omalle, nimetylle rivilleen" in {
      val hetutonRivi = aggregaattiRivit.find(_.oppilaanKotikunta.contains(t.get("raportti-excel-default-value-hetuton")))

      hetutonRivi shouldBe defined
      hetutonRivi.get.kotikunnanKoodi shouldBe empty
      hetutonRivi.get.seitsemänKaksitoista should be(1)
      aggregaattiRivit.find(_.oppilaanKotikunta.isEmpty) shouldBe None
    }

    "Oppijat-välilehdellä on yksi rivi jokaista aggregaattivälilehdellä laskettua oppijaa kohden" in {
      oppijatRivit.length shouldBe aggregaattiRivit.map(_.yhteensä).sum
    }

    "Oppijat-välilehti - esiopetusoppijan luokka-asteena näytetään esiopetus eikä koulutuskoodia" in {
      val rivi = oppijatRivit.find(_.oppijaNumero.contains(KoskiSpecificMockOppijat.kotikuntalaskelmaEsiopetus.oid))

      rivi.get.luokkaAste shouldBe Some(t.get("raportti-excel-default-value-esiopetus-lyhyt"))
      rivi.get.luokka shouldBe None
    }

    "Oppijat-välilehti - tavallisen oppijan tiedot näytetään sellaisenaan" in {
      val kaisanOid = KoskiSpecificMockOppijat.kotikuntalaskelmaKuusivuotias.oid
      val rivi = oppijatRivit.find(_.oppijaNumero.contains(kaisanOid))

      rivi shouldBe defined
      rivi.get.etunimet shouldBe Some("Kaisa")
      rivi.get.sukunimi shouldBe Some("Kuusi")
      rivi.get.kotikunta shouldBe Some("Jyväskylä")
      rivi.get.oppilaitos shouldBe Some("Aapajoen koulu")
      rivi.get.luokkaAste shouldBe Some("1")
      rivi.get.kuusi shouldBe true
      rivi.get.seitsemänKaksitoista shouldBe false
      rivi.get.kolmetoistaViisitoista shouldBe false
      rivi.get.kuusitoistaErityisenTuenPerusteella shouldBe false
      rivi.get.kuusitoistaEiErityisenTuenPerusteella shouldBe false
    }

    "Raportointipäivänä kotikuntaa vaihtanut oppija lasketaan vain uuteen kotikuntaansa" in {
      aggregaattiRivit.find(_.oppilaanKotikunta.contains("Vantaa")) shouldBe None
      aggregaattiRivit.find(_.oppilaanKotikunta.contains("Helsinki")).get.kolmetoistaViisitoista should be(1)

      val kalle = oppijatRivit.find(_.oppijaNumero.contains(KoskiSpecificMockOppijat.kotikuntalaskelmaKolmetoistaViisitoista.oid))
      kalle.get.kotikunta shouldBe Some("Helsinki")
    }

    "Oppijat-välilehti - luokka-aste vastaa suunnilleen oppijan ikää" in {
      val kallenOid = KoskiSpecificMockOppijat.kotikuntalaskelmaKolmetoistaViisitoista.oid
      val rivi = oppijatRivit.find(_.oppijaNumero.contains(kallenOid))

      rivi shouldBe defined
      rivi.get.luokkaAste shouldBe Some("8")
      rivi.get.luokka shouldBe Some("8A")
    }

    "Oppijat-välilehti - turvakiellon alaisen oppijan tunnistetiedot piilotetaan mutta ikäryhmälippu näkyy" in {
      val turvakieltoRivit = oppijatRivit.filter(_.oppijaNumero.contains("Turvakielto"))

      turvakieltoRivit.length should be >= 2

      turvakieltoRivit.foreach { rivi =>
        rivi.oppijaNumero shouldBe Some("Turvakielto")
        rivi.hetu shouldBe None
        rivi.yksiloity shouldBe None
        rivi.etunimet shouldBe None
        rivi.sukunimi shouldBe None
        rivi.kotikunta shouldBe None
        rivi.oppilaitos shouldBe None
        rivi.luokkaAste shouldBe None
        rivi.luokka shouldBe None
      }
      turvakieltoRivit.exists(_.seitsemänKaksitoista) shouldBe true
    }

    "Oppijat-välilehti - turvakiellon alaiset oppijat ovat listan lopussa" in {
      val ensimmäinenTurvakieltoIndeksi = oppijatRivit.indexWhere(_.oppijaNumero.contains("Turvakielto"))

      ensimmäinenTurvakieltoIndeksi should be >= 0
      oppijatRivit.drop(ensimmäinenTurvakieltoIndeksi).foreach { rivi =>
        rivi.oppijaNumero shouldBe Some("Turvakielto")
      }
    }

    "Oppijat-välilehti - hetuton oppija näkyy rivinä mutta ilman kotikuntaa" in {
      val hetutonOid = KoskiSpecificMockOppijat.kotikuntalaskelmaHetuton.oid
      val rivi = oppijatRivit.find(_.oppijaNumero.contains(hetutonOid))

      rivi shouldBe defined
      rivi.get.etunimet shouldBe Some("Heikki-Lapsi")
      rivi.get.kotikunta shouldBe None
      rivi.get.seitsemänKaksitoista shouldBe true
    }

    "Kotiopetuksessa oleva oppija ei näy raportilla lainkaan" in {
      val kotiopetusOid = KoskiSpecificMockOppijat.kotikuntalaskelmaKotiopetus.oid

      oppijatRivit.find(_.oppijaNumero.contains(kotiopetusOid)) shouldBe None
      aggregaattiRivit.find(_.oppilaanKotikunta.contains("Jyväskylä")).get.seitsemänKaksitoista should be(1)
    }

    "Esiopetusoppija näkyy raportilla omalla, perusopetuksesta erillisellä haarallaan" in {
      val esiopetusOid = KoskiSpecificMockOppijat.kotikuntalaskelmaEsiopetus.oid
      val rivi = oppijatRivit.find(_.oppijaNumero.contains(esiopetusOid))

      rivi shouldBe defined
      rivi.get.etunimet shouldBe Some("Elias")
      rivi.get.kotikunta shouldBe Some("Helsinki")
      rivi.get.kuusi shouldBe true
      aggregaattiRivit.find(_.oppilaanKotikunta.contains("Helsinki")).get.kuusi should be >= 1
    }

    "Kansainvälisen koulun oppija, jonka koulutusmoduuli alkoi edellisenä lukuvuotena, ei näy raportilla" in {
      val oid = KoskiSpecificMockOppijat.kotikuntalaskelmaKansainvalinenEdellinenLukuvuosi.oid

      oppijatRivit.find(_.oppijaNumero.contains(oid)) shouldBe None
      aggregaattiRivit.find(_.oppilaanKotikunta.contains("Helsinki")).get.seitsemänKaksitoista should be(2)
    }

    // Muokkaavat fixtuurin opiskeluoikeuksia, joten viimeisinä
    "Oppijat-välilehden luokkatiedot valitaan samalta, raportointipäivänä ajankohtaiselta suoritukselta" - {
      "Vuosiluokan rinnalla oleva perusopetuksen oppimäärä ei näy luokka-asteena" in {
        val kaisa = KoskiSpecificMockOppijat.kotikuntalaskelmaKuusivuotias
        korvaaSuoritukset(kaisa)(PerusopetusExampleData.perusopetuksenOppimääränSuoritusKesken.copy(toimipiste = oppilaitos(aapajoenKoulu)) :: _)

        val rivi = oppijanRivi(kaisa)
        rivi.luokkaAste shouldBe Some("1")
        rivi.luokka shouldBe Some("1A")
      }

      "Raportointipäivän jälkeen alkava vuosiluokka ei ole vielä ajankohtainen" in {
        val kalle = KoskiSpecificMockOppijat.kotikuntalaskelmaKolmetoistaViisitoista
        korvaaSuoritukset(kalle)(_ => List(
          vuosiluokka(8, "8A", date(2025, 8, 1), vahvistuspäivä = Some(date(2026, 5, 30))),
          vuosiluokka(9, "9A", raportointipäivä.plusDays(14))
        ))

        val rivi = oppijanRivi(kalle)
        rivi.luokkaAste shouldBe Some("8")
        rivi.luokka shouldBe Some("8A")
      }

      "Luokka otetaan samalta vuosiluokalta kuin luokka-aste" in {
        val ilmari = KoskiSpecificMockOppijat.kotikuntalaskelmaKuusitoistaEiErityista
        korvaaSuoritukset(ilmari)(_ => List(
          vuosiluokka(8, "Sininen", date(2022, 8, 1), vahvistuspäivä = Some(date(2023, 5, 30))),
          vuosiluokka(9, "9A", date(2023, 8, 1))
        ))

        val rivi = oppijanRivi(ilmari)
        rivi.luokkaAste shouldBe Some("9")
        rivi.luokka shouldBe Some("9A")
      }

      "Raportointipäivänä koulua vaihtanut oppija näytetään läsnä-tilaisen opiskeluoikeutensa tiedoilla" in {
        val sami = KoskiSpecificMockOppijat.kotikuntalaskelmaSeitsemanKaksitoista
        val vanha = perusopetuksenOpiskeluoikeus(sami)
        val eronnut = vanha.copy(
          suoritukset = List(vuosiluokka(3, "3B", date(2022, 8, 1))),
          tila = NuortenPerusopetuksenOpiskeluoikeudenTila(List(
            NuortenPerusopetuksenOpiskeluoikeusjakso(date(2022, 8, 1), opiskeluoikeusLäsnä),
            NuortenPerusopetuksenOpiskeluoikeusjakso(raportointipäivä, opiskeluoikeusEronnut)
          ))
        )
        val uusi = PerusopetuksenOpiskeluoikeus(
          oppilaitos = Some(oppilaitos(jyväskylänNormaalikoulu)),
          suoritukset = List(vuosiluokka(3, "3A", raportointipäivä).copy(toimipiste = oppilaitos(jyväskylänNormaalikoulu))),
          tila = NuortenPerusopetuksenOpiskeluoikeudenTila(List(NuortenPerusopetuksenOpiskeluoikeusjakso(raportointipäivä, opiskeluoikeusLäsnä)))
        )
        putOppija(Oppija(sami, List(eronnut, uusi))) {
          verifyResponseStatusOk()
        }
        reloadRaportointikanta()

        val rivi = kotikuntalaskelmaBuilder
          .buildOppijat(Seq(aapajoenKoulu, jyväskylänNormaalikoulu), raportointipäivä, t)(session(defaultUser))
          .rows.map(_.asInstanceOf[KotikuntalaskelmaOppijaRow])
          .find(_.oppijaNumero.contains(sami.oid)).get
        rivi.oppilaitos shouldBe Some("Jyväskylän normaalikoulu")
        rivi.luokkaAste shouldBe Some("3")
        rivi.luokka shouldBe Some("3A")
      }
    }

    "Päällekkäisillä opiskeluoikeuksilla eri tukitiedoin 16-vuotias lasketaan vain erityisen tuen sarakkeeseen" in {
      val essi = KoskiSpecificMockOppijat.kotikuntalaskelmaKuusitoistaErityinen
      val putaanKoulu = "1.2.246.562.10.36415898307"
      val ilmanTukea = PerusopetuksenOpiskeluoikeus(
        oppilaitos = Some(oppilaitos(putaanKoulu)),
        suoritukset = List(vuosiluokka(9, "9B", date(2026, 8, 1)).copy(toimipiste = oppilaitos(putaanKoulu))),
        tila = NuortenPerusopetuksenOpiskeluoikeudenTila(List(NuortenPerusopetuksenOpiskeluoikeusjakso(date(2026, 8, 1), opiskeluoikeusLäsnä)))
      )
      putOppija(Oppija(essi, List(perusopetuksenOpiskeluoikeus(essi), ilmanTukea)), headers = authHeaders(MockUsers.paakayttaja) ++ jsonContent) {
        verifyResponseStatusOk()
      }
      reloadRaportointikanta()

      val jyväskyläRivi = kotikuntalaskelmaBuilder
        .build(Seq(aapajoenKoulu, putaanKoulu), raportointipäivä, t)(session(defaultUser))
        .rows.map(_.asInstanceOf[KotikuntalaskelmaRow])
        .find(_.oppilaanKotikunta.contains("Jyväskylä")).get
      jyväskyläRivi.kuusitoistaErityisenTuenPerusteella shouldBe 1
      jyväskyläRivi.kuusitoistaEiErityisenTuenPerusteella shouldBe 0

      val essinRivi = kotikuntalaskelmaBuilder
        .buildOppijat(Seq(aapajoenKoulu, putaanKoulu), raportointipäivä, t)(session(defaultUser))
        .rows.map(_.asInstanceOf[KotikuntalaskelmaOppijaRow])
        .find(_.oppijaNumero.contains(essi.oid)).get
      essinRivi.kuusitoistaErityisenTuenPerusteella shouldBe true
      essinRivi.kuusitoistaEiErityisenTuenPerusteella shouldBe false
    }

    "Toiminta-alueittain opiskeleva 16-vuotias lasketaan erityisen tuen sarakkeeseen" in {
      val ilmari = KoskiSpecificMockOppijat.kotikuntalaskelmaKuusitoistaEiErityista
      val oo = perusopetuksenOpiskeluoikeus(ilmari)
      val toimintaAlueittain = oo.copy(lisätiedot = Some(PerusopetuksenOpiskeluoikeudenLisätiedot(
        toimintaAlueittainOpiskelu = Some(List(Aikajakso(date(2026, 8, 1), None))),
        tuenPäätöksenJaksot = Some(List(Tukijakso(Some(date(2026, 8, 1)), None)))
      )))
      putOppija(Oppija(ilmari, List(toimintaAlueittain)), headers = authHeaders(MockUsers.paakayttaja) ++ jsonContent) {
        verifyResponseStatusOk()
      }
      reloadRaportointikanta()

      val helsinkiRivi = kotikuntalaskelmaBuilder
        .build(Seq(aapajoenKoulu), raportointipäivä, t)(session(defaultUser))
        .rows.map(_.asInstanceOf[KotikuntalaskelmaRow])
        .find(_.oppilaanKotikunta.contains("Helsinki")).get
      helsinkiRivi.kuusitoistaErityisenTuenPerusteella shouldBe 1
      helsinkiRivi.kuusitoistaEiErityisenTuenPerusteella shouldBe 0

      val ilmarinRivi = uudetOppijatRivit.find(_.oppijaNumero.contains(ilmari.oid)).get
      ilmarinRivi.kuusitoistaErityisenTuenPerusteella shouldBe true
      ilmarinRivi.kuusitoistaEiErityisenTuenPerusteella shouldBe false
    }

    "Ostopalveluna tai palvelusetelillä järjestetty esiopetus näkyy ostavan kunnan raportilla" - {
      lazy val elias = KoskiSpecificMockOppijat.kotikuntalaskelmaEsiopetus
      lazy val kunnanOppilaitosOidit = RaportitAccessResolver(application).kyselyOiditOrganisaatiolle(helsinginKaupunki).toSeq
      lazy val palveluntuottajanOidit = RaportitAccessResolver(application).kyselyOiditOrganisaatiolle(päiväkotiTouhulanJärjestäjä).toSeq

      def lisääOstopalveluesiopetus(järjestämismuoto: String): Unit = {
        val muoto = Some(Koodistokoodiviite(järjestämismuoto, "vardajarjestamismuoto"))
        val aiempi = getOpiskeluoikeudet(elias.oid, MockUsers.helsinkiTallentaja).collectFirst { case oo: EsiopetuksenOpiskeluoikeus if oo.järjestämismuoto.isDefined => oo }
        val ostopalvelu = aiempi.map(_.copy(järjestämismuoto = muoto)).getOrElse(EsiopetuksenOpiskeluoikeus(
          oppilaitos = None,
          suoritukset = List(ExamplesEsiopetus.päiväkotisuoritus(päiväkotiTouhula).copy(vahvistus = None, muutSuorituskielet = None)),
          tila = NuortenPerusopetuksenOpiskeluoikeudenTila(List(NuortenPerusopetuksenOpiskeluoikeusjakso(date(2026, 8, 1), opiskeluoikeusLäsnä))),
          järjestämismuoto = muoto
        ))
        putOppija(Oppija(elias, List(ostopalvelu)), headers = authHeaders(MockUsers.helsinkiTallentaja) ++ jsonContent) {
          verifyResponseStatusOk()
        }
        reloadRaportointikanta()
      }

      def eliaksenOppilaitokset(oidit: Seq[String]) = kotikuntalaskelmaBuilder
        .buildOppijat(oidit, raportointipäivä, t)(session(defaultUser))
        .rows.map(_.asInstanceOf[KotikuntalaskelmaOppijaRow])
        .filter(_.oppijaNumero.contains(elias.oid))
        .flatMap(_.oppilaitos)

      "Ostopalvelu (JM02)" in {
        lisääOstopalveluesiopetus("JM02")
        eliaksenOppilaitokset(kunnanOppilaitosOidit) should contain(päiväkotiTouhulaNimi)
        eliaksenOppilaitokset(palveluntuottajanOidit) shouldBe empty
      }

      "Palveluseteli (JM03)" in {
        lisääOstopalveluesiopetus("JM03")
        eliaksenOppilaitokset(kunnanOppilaitosOidit) should contain(päiväkotiTouhulaNimi)
        eliaksenOppilaitokset(palveluntuottajanOidit) shouldBe empty
      }
    }
  }
}
