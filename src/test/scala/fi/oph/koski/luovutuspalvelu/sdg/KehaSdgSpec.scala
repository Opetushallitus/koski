package fi.oph.koski.luovutuspalvelu.sdg

import fi.oph.koski.{KoskiApplicationForTests, KoskiHttpSpec}
import fi.oph.koski.api.misc.OpiskeluoikeusTestMethodsAmmatillinen
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.koskiuser.{KoskiSpecificSession, MockUser, MockUsers}
import fi.oph.koski.ytr.YtrConversionUtils
import fi.oph.koski.log.AuditLogTester
import fi.oph.koski.schema.OpiskeluoikeudenTyyppi
import fi.oph.koski.ytr.MockYtrClient
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.{BeforeAndAfterAll, BeforeAndAfterEach}


class KehaSdgSpec
  extends AnyFreeSpec
    with KoskiHttpSpec
    with OpiskeluoikeusTestMethodsAmmatillinen
    with Matchers
    with BeforeAndAfterAll
    with BeforeAndAfterEach {

  private val sdgCertificateHeaders: Headers = Map(
    "x-amzn-mtls-clientcert-subject" -> "CN=sdg",
    "x-amzn-mtls-clientcert-serial-number" -> "123",
    "x-amzn-mtls-clientcert-issuer" -> "CN=mock-issuer",
    "X-Forwarded-For" -> "0.0.0.0"
  )

  override def afterEach(): Unit = {
    super.afterEach()
    MockYtrClient.reset()
  }

  "Yhden oppijan hakeminen onnistuu ja tuottaa auditlog viestin" in {
    AuditLogTester.clearMessages()
    postHetu(KoskiSpecificMockOppijat.amis.hetu.get) {
      verifyResponseStatusOk()
      AuditLogTester.verifyLastAuditLogMessageForOperation(Map("operation" -> "SDG_OPISKELUOIKEUS_HAKU", "target" -> Map("oppijaHenkiloOid" -> KoskiSpecificMockOppijat.amis.oid)))
    }
  }

  "Oppija, joka löytyy vain Virrasta, eikä oppijanumerorekisteristä, palautetaan" in {
    postHetu("080795-884U") {
      verifyResponseStatusOk()
      JsonSerializer.parse[SdgOppija](body).opiskeluoikeudet.map(_.tyyppi.koodiarvo) should contain(OpiskeluoikeudenTyyppi.korkeakoulutus.koodiarvo)
    }
  }

  "Oppija, joka löytyy vain YTR:stä, eikä oppijanumerorekisteristä, palautetaan" in {
    postHetu("140940-558L") {
      verifyResponseStatusOk()
      JsonSerializer.parse[SdgOppija](body).opiskeluoikeudet.map(_.tyyppi.koodiarvo) should contain(OpiskeluoikeudenTyyppi.ylioppilastutkinto.koodiarvo)
    }
  }

  "Tuetut opiskeluoikeus- ja suoritustyypit tulevat läpi" in {
    val tuetutTyypit = List(
      (OpiskeluoikeudenTyyppi.ammatillinenkoulutus, classOf[SdgAmmatillisenTutkinnonSuoritus], KoskiSpecificMockOppijat.ammattilainen),
      (OpiskeluoikeudenTyyppi.ammatillinenkoulutus, classOf[SdgAmmatillisenTutkinnonOsittainenUseastaTutkinnostaSuoritus], KoskiSpecificMockOppijat.osittainenAmmattitutkintoUseastaTutkinnostaValmis),
      (OpiskeluoikeudenTyyppi.ammatillinenkoulutus, classOf[SdgAmmatillisenTutkinnonOsaTaiOsia], KoskiSpecificMockOppijat.osittainenammattitutkinto),
      (OpiskeluoikeudenTyyppi.diatutkinto, classOf[SdgDIATutkinnonSuoritus], KoskiSpecificMockOppijat.dia),
      (OpiskeluoikeudenTyyppi.diatutkinto, classOf[SdgDIAValmistavanVaiheenSuoritus], KoskiSpecificMockOppijat.dia),
      (OpiskeluoikeudenTyyppi.ebtutkinto, classOf[SdgEBTutkinnonPäätasonSuoritus], KoskiSpecificMockOppijat.europeanSchoolOfHelsinki),
      (OpiskeluoikeudenTyyppi.europeanschoolofhelsinki, classOf[SdgSecondaryLowerVuosiluokanSuoritus], KoskiSpecificMockOppijat.europeanSchoolOfHelsinki),
      (OpiskeluoikeudenTyyppi.europeanschoolofhelsinki, classOf[SdgSecondaryUpperVuosiluokanSuoritus], KoskiSpecificMockOppijat.europeanSchoolOfHelsinki),
      (OpiskeluoikeudenTyyppi.ibtutkinto, classOf[SdgIBTutkinnonSuoritus], KoskiSpecificMockOppijat.ibFinal),
      (OpiskeluoikeudenTyyppi.ibtutkinto, classOf[SdgPreIBSuoritus2015], KoskiSpecificMockOppijat.ibFinal),
      (OpiskeluoikeudenTyyppi.ibtutkinto, classOf[SdgPreIBSuoritus2019], KoskiSpecificMockOppijat.ibPreIB2019),
      (OpiskeluoikeudenTyyppi.korkeakoulutus, classOf[SdgKorkeakoulututkinnonSuoritus], KoskiSpecificMockOppijat.dippainssi),
      (OpiskeluoikeudenTyyppi.lukiokoulutus, classOf[SdgLukionOppimääränSuoritus2015], KoskiSpecificMockOppijat.lukiolainen),
      (OpiskeluoikeudenTyyppi.lukiokoulutus, classOf[SdgLukionOppimääränSuoritus2019], KoskiSpecificMockOppijat.uusiLukio),
      (OpiskeluoikeudenTyyppi.ylioppilastutkinto, classOf[SdgYlioppilastutkinnonSuoritus], KoskiSpecificMockOppijat.ylioppilas),
    )

    tuetutTyypit.foreach { case ( ooTyyppi, expectedSuoritusClass, oppija) =>
      postHetu(oppija.hetu.get) {
        verifyResponseStatusOk()
        val response = JsonSerializer.parse[SdgOppija](body)

        response.opiskeluoikeudet.find(oo =>
          oo.tyyppi == ooTyyppi &&
            oo.suoritukset.exists(expectedSuoritusClass.isInstance)
        ).getOrElse(
          fail(s"Oppijalta ${oppija.oid} ei löydy suoritusta ${expectedSuoritusClass.getSimpleName}")
        )
      }
    }
  }

  "Lukion osasuoritukset tulevat läpi" in {
    val hetu = KoskiSpecificMockOppijat.uusiLukio.hetu.get
    postHetu(hetu) {
      verifyResponseStatusOk()
      val response = JsonSerializer.parse[SdgOppija](body)

      val suoritus = response.opiskeluoikeudet
        .flatMap(_.suoritukset)
        .find(_.tyyppi.koodiarvo == "lukionoppimaara")
        .getOrElse(fail("Suoritusta tyyppiä lukionoppimaara ei löydy"))

      val osasuoritukset = suoritus.osasuoritukset.getOrElse(fail("Osasuorituksia ei löydy"))
      osasuoritukset should not be empty

      val oppiaineet = osasuoritukset.collect { case o: SdgLukionOppiaineenSuoritus2019 => o }
      withClue("Oppiaineet (SdgLukionOppiaineenSuoritus2019) puuttuvat osasuorituksista") {
        oppiaineet should not be empty
      }

      body should not include ("\"suoritettuErityisenäTutkintona\"")
    }
  }

  "Lukio 2019: kaikki tuetut osasuoritustyypit tulevat läpi" in {
    val hetu = KoskiSpecificMockOppijat.uusiLukio.hetu.get
    postHetu(hetu) {
      verifyResponseStatusOk()
      val response = JsonSerializer.parse[SdgOppija](body)

      val suoritus = response.opiskeluoikeudet
        .flatMap(_.suoritukset)
        .collect { case s: SdgLukionOppimääränSuoritus2019 => s }
        .headOption
        .getOrElse(fail("Suoritusta SdgLukionOppimääränSuoritus2019 ei löydy"))

      val outer = suoritus.osasuoritukset.getOrElse(Nil)
      val oppiaineet = outer.collect { case o: SdgLukionOppiaineenSuoritus2019 => o }
      val muutOpinnot = outer.collect { case o: SdgMuidenLukioOpintojenSuoritus2019 => o }

      withClue("SdgLukionOppiaineenSuoritus2019 puuttuu") { oppiaineet should not be empty }
      withClue("SdgMuidenLukioOpintojenSuoritus2019 puuttuu") { muutOpinnot should not be empty }

      val oppiaineInner = oppiaineet.flatMap(_.osasuoritukset.getOrElse(Nil))
      withClue("SdgLukionModuulinSuoritusOppiaineissa2019 puuttuu oppiaineen alta") {
        oppiaineInner.collect { case o: SdgLukionModuulinSuoritusOppiaineissa2019 => o } should not be empty
      }

      val muuInner = muutOpinnot.flatMap(_.osasuoritukset.getOrElse(Nil))
      withClue("SdgLukionModuulinSuoritusMuissaOpinnoissa2019 puuttuu muun opinnon alta") {
        muuInner.collect { case o: SdgLukionModuulinSuoritusMuissaOpinnoissa2019 => o } should not be empty
      }
      withClue("SdgLukionPaikallisenOpintojaksonSuoritus2019 puuttuu muun opinnon alta") {
        muuInner.collect { case o: SdgLukionPaikallisenOpintojaksonSuoritus2019 => o } should not be empty
      }
    }
  }

  "Lukio 2015 osasuoritukset tulevat läpi" in {
    val hetu = KoskiSpecificMockOppijat.lukiolainen.hetu.get
    postHetu(hetu) {
      verifyResponseStatusOk()
      val response = JsonSerializer.parse[SdgOppija](body)

      val suoritus = response.opiskeluoikeudet
        .flatMap(_.suoritukset)
        .find(_.isInstanceOf[SdgLukionOppimääränSuoritus2015])
        .getOrElse(fail("Suoritusta SdgLukionOppimääränSuoritus2015 ei löydy"))

      val osasuoritukset = suoritus.osasuoritukset.getOrElse(fail("Osasuorituksia ei löydy"))
      osasuoritukset should not be empty

      val oppiaineet = osasuoritukset.collect { case o: SdgLukionOppiaineenSuoritus2015 => o }
      withClue("Oppiaineet (SdgLukionOppiaineenSuoritus2015) puuttuvat osasuorituksista") {
        oppiaineet should not be empty
      }
    }
  }

  "Rajapinnan parametrit" in {
    val hetu = KoskiSpecificMockOppijat.ammattilainen.hetu.get

    val paramCombinations = List(
      (true, false),
      (false, false),
      (true, true),
      (false, true)
    )

    paramCombinations.foreach { case (osasuorituksetMukaan, vainVahvistetut) =>
      withClue(
        s"osasuoritukset=$osasuorituksetMukaan, vainVahvistetut=$vainVahvistetut"
      ) {
        postHetu(hetu, osasuorituksetMukaan, vainVahvistetut) {
          verifyResponseStatusOk()
          val response = JsonSerializer.parse[SdgOppija](body)

          val oo = response.opiskeluoikeudet.find(oo =>
            oo.suoritukset.exists(_.tyyppi.koodiarvo == "ammatillinentutkinto")
          ).getOrElse(
            fail(s"Opiskeluoikeutta jolla ammatillinentutkinto ei löydy")
          )

          if (osasuorituksetMukaan && oo.suoritukset.forall {
            _.osasuoritukset.isEmpty
          }) {
            fail("Osasuorituksia ei löydy yhdeltäkään suoritukselta (testidatassa pitäisi olla)")
          }

          if (!osasuorituksetMukaan && oo.suoritukset.exists(s =>
            s.osasuoritukset.exists(_.nonEmpty))) {
            fail("Osasuorituksia mukana vaikkei pitäisi")
          }

          if (vainVahvistetut && oo.suoritukset.exists(_.vahvistus.isEmpty)) {
            fail("Vahvistamaton suoritus mukana vaikka vainVahvistetut=t")
          }

          if (!vainVahvistetut && oo.suoritukset.forall(_.vahvistus.isEmpty)) {
            fail("Vahvistamaton suoritus puuttuu (testidatassa pitäisi olla)")
          }
        }
      }
    }
  }

  "Lukio ei paljasta tunnustettu-kenttää mutta tunnustettuBoolean tulee läpi" in {
    getOppija(KoskiSpecificMockOppijat.lukiolainen.oid) {
      verifyResponseStatusOk()
      body should include ("\"tunnustettu\"")
    }

    postHetu(KoskiSpecificMockOppijat.lukiolainen.hetu.get) {
      verifyResponseStatusOk()
      body should not include ("\"tunnustettu\"")
      body should include("\"tunnustettuBoolean\":true")
      body should include("\"tunnustettuBoolean\":false")
    }
  }

  "ESH ei sisällä jääLuokalle-kenttää" in {
    getOppija(KoskiSpecificMockOppijat.lukiolainen.oid) {
      verifyResponseStatusOk()
      body should include ("\"jääLuokalle\"")
    }
    postHetu(KoskiSpecificMockOppijat.lukiolainen.hetu.get) {
      verifyResponseStatusOk()
      body should not include ("\"jääLuokalle\"")
    }
  }

  "YO-opiskeluoikeuden oppilaitos on aina Ylioppilastutkintolautakunta" in {
    postHetu(KoskiSpecificMockOppijat.ylioppilas.hetu.get) {
      verifyResponseStatusOk()
      val response = JsonSerializer.parse[SdgOppija](body)

      val yoOo = response.opiskeluoikeudet.find(
        _.tyyppi == OpiskeluoikeudenTyyppi.ylioppilastutkinto
      ).getOrElse(fail("YO-opiskeluoikeutta ei löydy"))

      yoOo.oppilaitos.map(_.oid) should equal(Some(YtrConversionUtils.ytlOid))
    }
  }

  "YO ei sisällä todistukselle kuulumattomia osasuorituksia" in {
    getOppija(KoskiSpecificMockOppijat.ylioppilas.oid) {
      verifyResponseStatusOk()
      body should include ("\"suoritusMukanaTodistuksella\":true")
      body should include ("\"suoritusMukanaTodistuksella\":false")
    }
  }

  "Valintatiedot" - {
    "palautetaan, kun valintatiedot=true" in {
      postHetu(KoskiSpecificMockOppijat.ammattilainen.hetu.get, valintatiedot = true) {
        verifyResponseStatusOk()
        val response = JsonSerializer.parse[SdgOppija](body)
        val valintatiedot = response.valintatiedot.getOrElse(fail("valintatiedot puuttuu vastauksesta"))
        valintatiedot.hakemukset should have length 1

        val hakemus = valintatiedot.hakemukset.head
        hakemus.hakemusOid shouldBe "1.2.246.562.11.00000000000001049800"
        hakemus.haunKohdejoukko.map(_.koodiarvo) shouldBe Some("12")
        hakemus.hakutapa.map(_.koodiarvo) shouldBe Some("01")
        hakemus.haku.oid shouldBe "1.2.246.562.29.00000000000000005467"
        hakemus.haku.nimi.get("fi") shouldBe "Yhteishaku kevät 2024"
        hakemus.hakutoiveet should have length 1

        val hakutoive = hakemus.hakutoiveet.head
        hakutoive.hakukohde.oid shouldBe "1.2.246.562.20.00000000000000005476"
        hakutoive.hakukohde.nimi.get("fi") shouldBe "Tietotekniikan koulutusohjelma"
        hakutoive.tarjoaja.map(_.oid) shouldBe Some("1.2.246.562.10.42160341923")
        hakutoive.koulutuksenAlkamiskausi.map(_.koodiarvo) shouldBe Some("S")
        hakutoive.koulutuksenAlkamisvuosi shouldBe Some("2024")
        hakutoive.valinnanTila.map(_.koodiarvo) shouldBe Some("hyvaksytty")
        hakutoive.vastaanotonTila.map(_.koodiarvo) shouldBe Some("vastaanottanutsitovasti")
        hakutoive.ilmoittautumisenTila.map(_.koodiarvo) shouldBe Some("lasna")
        hakutoive.johtaaTutkintoon shouldBe Some(true)
        hakutoive.nqf.map(_.koodiarvo) shouldBe List("6")
        hakutoive.eqf.map(_.koodiarvo) shouldBe List("6")
        hakutoive.opintojenLaajuus.flatMap(_.yksikkö).map(_.koodiarvo) shouldBe Some("2")
        hakutoive.opintojenLaajuus.flatMap(_.laajuus) shouldBe Some(240)
      }
    }

    "palautetaan henkilö ja valintatiedot, vaikka oppijalla ei ole opiskeluoikeuksia" in {
      postHetu(KoskiSpecificMockOppijat.eiKoskessa.hetu.get, valintatiedot = true) {
        verifyResponseStatusOk()
        val response = JsonSerializer.parse[SdgOppija](body)
        response.henkilö.oid shouldBe KoskiSpecificMockOppijat.eiKoskessa.oid
        response.opiskeluoikeudet shouldBe empty
        response.valintatiedot.map(_.hakemukset.map(_.hakemusOid)) shouldBe Some(List("1.2.246.562.11.00000000000001234572"))
      }
    }

    "oppijaa ilman opiskeluoikeuksia ei palauteta ilman valintatiedot-parametria" in {
      postHetu(KoskiSpecificMockOppijat.eiKoskessa.hetu.get) {
        verifyResponseStatus(404)
      }
    }

    "valintatiedot-kenttää ei palauteta ilman parametria" in {
      postHetu(KoskiSpecificMockOppijat.ammattilainen.hetu.get) {
        verifyResponseStatusOk()
        body should not include ("\"valintatiedot\"")
        JsonSerializer.parse[SdgOppija](body).valintatiedot shouldBe None
      }
    }

    "palautetaan tyhjänä, kun Ovarasta ei löydy tietoja" in {
      postHetu(KoskiSpecificMockOppijat.dippainssi.hetu.get, valintatiedot = true) {
        verifyResponseStatusOk()
        val response = JsonSerializer.parse[SdgOppija](body)
        response.valintatiedot shouldBe Some(SdgValintatieto(hakemukset = Nil))
      }
    }

    "haetaan oppijan master-oidilla, kun hetu kuuluu slave-oppijalle" in {
      postHetu(KoskiSpecificMockOppijat.slaveAmmattilainen.henkilö.hetu.get, valintatiedot = true) {
        verifyResponseStatusOk()
        val response = JsonSerializer.parse[SdgOppija](body)
        response.henkilö.oid shouldBe KoskiSpecificMockOppijat.masterYlioppilasJaAmmattilainen.oid
        response.valintatiedot.map(_.hakemukset.map(_.hakemusOid)) shouldBe Some(List("1.2.246.562.11.00000000000001234569"))
      }
    }

    "palauttaa 503, kun Ovara ei ole käytettävissä" in {
      postHetu(KoskiSpecificMockOppijat.koululainen.hetu.get, valintatiedot = true) {
        verifyResponseStatus(503, KoskiErrorCategory.unavailable.ovara())
      }
    }

    "ei kutsu Ovaraa ilman valintatiedot-parametria, vaikka Ovara ei olisi käytettävissä" in {
      postHetu(KoskiSpecificMockOppijat.koululainen.hetu.get) {
        verifyResponseStatusOk()
        body should not include ("\"valintatiedot\"")
        JsonSerializer.parse[SdgOppija](body).opiskeluoikeudet shouldBe empty
      }
    }

    "palauttaa 500, kun Ovaran data on virheellistä" in {
      postHetu(KoskiSpecificMockOppijat.amis.hetu.get, valintatiedot = true) {
        verifyResponseStatus(500, KoskiErrorCategory.internalError("Valintatietojen käsittelyssä tapahtui odottamaton virhe."))
      }
    }

    "palauttaa 500, kun Ovara palauttaa tuntemattoman tila-arvon" in {
      postHetu(KoskiSpecificMockOppijat.lukiolainen.hetu.get, valintatiedot = true) {
        verifyResponseStatus(500, KoskiErrorCategory.internalError("Valintatietojen käsittelyssä tapahtui odottamaton virhe."))
      }
    }

    "tuotannossa" - {
      implicit val session: KoskiSpecificSession = KoskiSpecificSession.systemUser
      val tuotannonSdgService = new SdgService(KoskiApplicationForTests) {
        override protected def valintatiedotKäytössä: Boolean = false
      }
      val valintatiedotPyydetty = SdgQueryParams(withValintatiedot = true)

      "ei palauteta, vaikka valintatiedot=true" in {
        val oppija = tuotannonSdgService.findOppijaByHetu(KoskiSpecificMockOppijat.ammattilainen.hetu.get, valintatiedotPyydetty)(session)
        oppija.map(_.valintatiedot) shouldBe Right(None)
      }

      "ei kutsuta Ovaraa, vaikka valintatiedot=true" in {
        val oppija = tuotannonSdgService.findOppijaByHetu(KoskiSpecificMockOppijat.koululainen.hetu.get, valintatiedotPyydetty)(session)
        oppija.map(_.valintatiedot) shouldBe Right(None)
      }

      "oppijaa ilman opiskeluoikeuksia ei palauteta, vaikka valintatiedot=true" in {
        val oppija = tuotannonSdgService.findOppijaByHetu(KoskiSpecificMockOppijat.eiKoskessa.hetu.get, valintatiedotPyydetty)(session)
        oppija.left.map(_.statusCode) shouldBe Left(404)
      }
    }
  }

  private def postHetu[A](
    hetu: String,
    osasuorituksetMukaan: Boolean = true,
    vainVahvistetut: Boolean = false,
    valintatiedot: Boolean = false
  )(f: => A): A = {
    val url =
      s"api/luovutuspalvelu/keha/sdg/hetu?osasuoritukset=$osasuorituksetMukaan&vainVahvistetut=$vainVahvistetut&valintatiedot=$valintatiedot"

    post(
      url,
      JsonSerializer.writeWithRoot(KehaSdgRequest(hetu)),
      headers = sdgCertificateHeaders ++ jsonContent
    )(f)
  }

  private def getOppija[A](
    oppijaOid: String,
    user: MockUser = MockUsers.ophkatselija
  )(f: => A): A = {
    val url =
      s"api/oppija/$oppijaOid"

    get(
      url,
      headers = authHeaders(user) ++ jsonContent
    )(f)
  }
}

case class KehaSdgRequest(hetu: String)
