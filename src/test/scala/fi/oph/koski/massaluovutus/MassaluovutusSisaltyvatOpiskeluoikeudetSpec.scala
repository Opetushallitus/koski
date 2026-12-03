package fi.oph.koski.massaluovutus

import com.typesafe.config.ConfigValueFactory.fromAnyRef
import fi.oph.koski.api.misc.{OpiskeluoikeudenMitätöintiJaPoistoTestMethods, OpiskeluoikeusTestMethodsAmmatillinen}
import fi.oph.koski.config.{Environment, KoskiApplication}
import fi.oph.koski.documentation.ExampleData
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.koskiuser.{KoskiSpecificSession, MockUsers, UserWithPassword}
import fi.oph.koski.log.AuditLogTester
import fi.oph.koski.massaluovutus.sisaltyvatopiskeluoikeudet.{MassaluovutusQuerySisaltyvatOpiskeluoikeudet, MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv, MassaluovutusQuerySisaltyvatOpiskeluoikeudetJson}
import fi.oph.koski.organisaatio.MockOrganisaatiot
import fi.oph.koski.schema.{AmmatillinenOpiskeluoikeus, OidOrganisaatio, SisältäväOpiskeluoikeus}
import fi.oph.koski.util.Wait
import fi.oph.scalaschema.Serializer.format
import org.json4s.JArray
import org.json4s.jackson.JsonMethods
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.{BeforeAndAfterAll, BeforeAndAfterEach}

import java.nio.charset.StandardCharsets
import java.time.temporal.ChronoUnit
import java.time.{LocalDate, LocalDateTime}

class MassaluovutusSisaltyvatOpiskeluoikeudetSpec
  extends AnyFreeSpec
    with MassaluovutusTestMethods
    with Matchers
    with BeforeAndAfterAll
    with BeforeAndAfterEach
    with OpiskeluoikeusTestMethodsAmmatillinen
    with OpiskeluoikeudenMitätöintiJaPoistoTestMethods {

  override def body: String = new String(response.bodyBytes, StandardCharsets.UTF_8)

  private val sisältävänAlkamispäivä = LocalDate.of(2020, 1, 1)
  private val sisältyvänAlkamispäivä = LocalDate.of(2021, 1, 1)

  // Stadin ammattiopiston (Helsingin kaupunki) opiskeluoikeus, johon Omnian opiskeluoikeus on merkitty sisältyväksi
  private var sisältävä: AmmatillinenOpiskeluoikeus = _
  private var sisältyvä: AmmatillinenOpiskeluoikeus = _
  // Toinen pari, jonka sisältävä opiskeluoikeus mitätöidään
  private var mitätöitySisältävä: AmmatillinenOpiskeluoikeus = _
  // Kolmas pari, jonka sisältyvä opiskeluoikeus mitätöidään
  private var mitätöitySisältyvä: AmmatillinenOpiskeluoikeus = _

  override protected def beforeAll(): Unit = {
    super.beforeAll()
    resetFixtures()

    sisältävä = setupOppijaWithAndGetOpiskeluoikeus(makeOpiskeluoikeus(alkamispäivä = sisältävänAlkamispäivä), KoskiSpecificMockOppijat.eero, MockUsers.stadinAmmattiopistoJaOppisopimuskeskusTallentaja)
    sisältyvä = createOpiskeluoikeus(KoskiSpecificMockOppijat.eero, sisältyväOmniassa(sisältävä), user = MockUsers.omniaTallentaja)

    mitätöitySisältävä = setupOppijaWithAndGetOpiskeluoikeus(makeOpiskeluoikeus(alkamispäivä = sisältävänAlkamispäivä), KoskiSpecificMockOppijat.eerola, MockUsers.stadinAmmattiopistoJaOppisopimuskeskusTallentaja)
    createOpiskeluoikeus(KoskiSpecificMockOppijat.eerola, sisältyväOmniassa(mitätöitySisältävä), user = MockUsers.omniaTallentaja)
    mitätöiOpiskeluoikeus(mitätöitySisältävä.oid.get, MockUsers.stadinAmmattiopistoJaOppisopimuskeskusTallentaja)

    val sisältäväMitätöidylle = setupOppijaWithAndGetOpiskeluoikeus(makeOpiskeluoikeus(alkamispäivä = sisältävänAlkamispäivä), KoskiSpecificMockOppijat.markkanen, MockUsers.stadinAmmattiopistoJaOppisopimuskeskusTallentaja)
    mitätöitySisältyvä = createOpiskeluoikeus(KoskiSpecificMockOppijat.markkanen, sisältyväOmniassa(sisältäväMitätöidylle), user = MockUsers.omniaTallentaja)
    mitätöiOpiskeluoikeus(mitätöitySisältyvä.oid.get, MockUsers.omniaTallentaja)
  }

  override protected def afterAll(): Unit = {
    resetFixtures()
    super.afterAll()
  }

  override protected def afterEach(): Unit = {
    super.afterEach()
    Wait.until { !app.massaluovutusService.hasWork }
    app.massaluovutusService.truncate()
  }

  private def sisältyväOmniassa(sisältävä: AmmatillinenOpiskeluoikeus, alkamispäivä: LocalDate = sisältyvänAlkamispäivä): AmmatillinenOpiskeluoikeus =
    makeOpiskeluoikeus(alkamispäivä = alkamispäivä, toimpiste = OidOrganisaatio(MockOrganisaatiot.omnia), oppilaitos = MockOrganisaatiot.omnia).copy(
      sisältyyOpiskeluoikeuteen = Some(SisältäväOpiskeluoikeus(sisältävä.oppilaitos.get, sisältävä.oid.get)),
    )

  private val query = MassaluovutusQuerySisaltyvatOpiskeluoikeudetJson(
    alkanutAikaisintaan = LocalDate.of(2020, 1, 1),
  )

  private def opiskeluoikeusOidit(url: String, user: UserWithPassword): List[String] =
    verifyResultAndContent(url, user) {
      (JsonMethods.parse(body) \ "opiskeluoikeudet").asInstanceOf[JArray].arr.map(oo => (oo \ "oid").extract[String])
    }

  "Sisältyvät opiskeluoikeudet" - {
    "Käyttöoikeudet ja parametrit" - {
      "Ei ole käytössä tuotantoympäristössä" in {
        val tuotantoConfig = app.config.withValue("env", fromAnyRef(Environment.Prod))
        implicit val session = MockUsers.helsinkiKatselija.toKoskiSpecificSession(app.käyttöoikeusRepository)
        val helsinginKysely = query.withOrganisaatioOid(MockOrganisaatiot.helsinginKaupunki)
        helsinginKysely.queryAllowed(KoskiApplication(tuotantoConfig)) should be(false)
        helsinginKysely.queryAllowed(app) should be(true)
      }

      "Ei onnistu väärän organisaation tietoihin" in {
        addQuery(query.withOrganisaatioOid(MockOrganisaatiot.jyväskylänNormaalikoulu), MockUsers.helsinkiKatselija) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Ei onnistu ilman LUOTTAMUKSELLINEN_KAIKKI_TIEDOT-roolia" in {
        addQuery(query.withOrganisaatioOid(MockOrganisaatiot.omnia), MockUsers.tallentajaEiLuottamuksellinen) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }
    }

    "Palauttaa sisältävän opiskeluoikeuden organisaatiolle toisen oppilaitoksen sisältyvän opiskeluoikeuden ja kirjaa sen audit-lokiin" in {
      AuditLogTester.clearMessages()
      val user = MockUsers.helsinkiKatselija
      val queryId = addQuerySuccessfully(query, user) { response =>
        response.query.asInstanceOf[MassaluovutusQuerySisaltyvatOpiskeluoikeudet].organisaatioOid should contain(MockOrganisaatiot.helsinginKaupunki)
        response.queryId
      }
      val complete = waitForCompletion(queryId, user)

      complete.files should have length 1
      complete.files.head should include(KoskiSpecificMockOppijat.eero.oid)
      verifyResultAndContent(complete.files.head, user) {
        val json = JsonMethods.parse(body)
        (json \ "henkilö" \ "oid").extract[String] should equal(KoskiSpecificMockOppijat.eero.oid)
        val opiskeluoikeudet = (json \ "opiskeluoikeudet").asInstanceOf[JArray].arr
        opiskeluoikeudet.map(oo => (oo \ "oid").extract[String]) should equal(List(sisältyvä.oid.get))
        (opiskeluoikeudet.head \ "oppilaitos" \ "oid").extract[String] should equal(MockOrganisaatiot.omnia)
        (opiskeluoikeudet.head \ "sisältyyOpiskeluoikeuteen" \ "oid").extract[String] should equal(sisältävä.oid.get)
      }

      val auditViestit = AuditLogTester.getLogMessages.map(JsonMethods.parse(_))
      val auditViesti = auditViestit.find(m =>
        (m \ "operation").extract[String] == "SISALTYVAT_OPISKELUOIKEUDET_KATSOMINEN" &&
          (m \ "target" \ "oppijaHenkiloOid").extractOpt[String].contains(KoskiSpecificMockOppijat.eero.oid)
      )
      auditViesti shouldBe defined
      (auditViesti.get \ "target" \ "opiskeluoikeusOid").extract[String] shouldBe sisältyvä.oid.get
      (auditViesti.get \ "target" \ "juuriOrganisaatio").extract[String] shouldBe MockOrganisaatiot.helsinginKaupunki
      (auditViesti.get \ "target" \ "hakuEhto").extract[String] shouldBe s"alkanutAikaisintaan=2020-01-01&organisaatio=${MockOrganisaatiot.helsinginKaupunki}"
      (auditViesti.get \ "target" \ "massaluovutusId").extract[String] shouldBe queryId
      (auditViesti.get \ "target" \ "massaluovutusTiedosto").extract[String] shouldBe complete.files.head.split("/").last
      auditViestit.map(m => (m \ "operation").extract[String]) should not contain "OPISKELUOIKEUS_HAKU"
    }

    "Kysely toimii myös sisältävän opiskeluoikeuden oppilaitokselle, ei vain koulutustoimijalle" in {
      val user = MockUsers.stadinAmmattiopistoKatselija
      val queryId = addQuerySuccessfully(query.withOrganisaatioOid(MockOrganisaatiot.stadinAmmattiopisto), user)(_.queryId)
      val complete = waitForCompletion(queryId, user)

      complete.files should have length 1
      opiskeluoikeusOidit(complete.files.head, user) should equal(List(sisältyvä.oid.get))
    }

    "Sisältyvän opiskeluoikeuden oma oppilaitos ei saa kyselyllä mitään" in {
      val user = MockUsers.omniaKatselija
      val queryId = addQuerySuccessfully(query, user)(_.queryId)
      val complete = waitForCompletion(queryId, user)

      complete.files shouldBe empty
    }

    "Hakuehdot kohdistuvat sisältyvään opiskeluoikeuteen, eivät sisältävään" in {
      val user = MockUsers.helsinkiKatselija

      // Sisältävä on alkanut ennen rajapäivää, sisältyvä sen jälkeen
      val rajapäiväSisältävänJälkeen = addQuerySuccessfully(query.copy(alkanutAikaisintaan = sisältävänAlkamispäivä.plusMonths(6)), user)(_.queryId)
      waitForCompletion(rajapäiväSisältävänJälkeen, user).files should have length 1

      val rajapäiväSisältyvänJälkeen = addQuerySuccessfully(query.copy(alkanutAikaisintaan = sisältyvänAlkamispäivä.plusDays(1)), user)(_.queryId)
      waitForCompletion(rajapäiväSisältyvänJälkeen, user).files shouldBe empty

      val väärääKoulutusmuotoa = addQuerySuccessfully(query.copy(koulutusmuoto = Some("lukiokoulutus")), user)(_.queryId)
      waitForCompletion(väärääKoulutusmuotoa, user).files shouldBe empty
    }

    "muuttunutJälkeen rajaa pois opiskeluoikeudet, joita ei ole muutettu annetun ajanhetken jälkeen" in {
      val user = MockUsers.helsinkiKatselija
      val aikaleima = app.opiskeluoikeusRepository.findByOid(sisältyvä.oid.get)(KoskiSpecificSession.systemUser).toOption.get
        .aikaleima.toLocalDateTime.truncatedTo(ChronoUnit.SECONDS)
      def eeronTiedosto(muuttunutJälkeen: LocalDateTime): Option[String] =
        waitForCompletion(addQuerySuccessfully(query.copy(muuttunutJälkeen = Some(muuttunutJälkeen)), user)(_.queryId), user)
          .files.find(_.contains(KoskiSpecificMockOppijat.eero.oid))

      eeronTiedosto(aikaleima) shouldBe defined
      eeronTiedosto(aikaleima.plusSeconds(1)) shouldBe None
    }

    "Palautettavat opiskeluoikeudet rajautuvat käyttäjän koulutusmuoto- ja suoritustyyppikohtaisiin oikeuksiin" in {
      // Sisältyvä on ammatillinen tutkinto; käyttäjillä on lukuoikeus sisältävän organisaatioon, mutta ei siihen
      val perusopetus = MockUsers.helsinkiPerusopetuksenKatselija
      waitForCompletion(addQuerySuccessfully(query.withOrganisaatioOid(MockOrganisaatiot.helsinginKaupunki), perusopetus)(_.queryId), perusopetus)
        .files shouldBe empty

      val telma = MockUsers.stadinTelma
      waitForCompletion(addQuerySuccessfully(query.withOrganisaatioOid(MockOrganisaatiot.stadinAmmattiopisto), telma)(_.queryId), telma)
        .files shouldBe empty
    }

    "Mitätöityyn opiskeluoikeuteen sisältyviä opiskeluoikeuksia ei palauteta" in {
      val user = MockUsers.helsinkiKatselija
      val queryId = addQuerySuccessfully(query, user)(_.queryId)
      val complete = waitForCompletion(queryId, user)

      complete.files.find(_.contains(KoskiSpecificMockOppijat.eerola.oid)) shouldBe None
    }

    "Mitätöity sisältyvä opiskeluoikeus palautetaan vain mitätöidyt-parametrilla, mitätöidyn sisältävän sisältyvää ei silloinkaan" in {
      val user = MockUsers.helsinkiKatselija
      val oletus = waitForCompletion(addQuerySuccessfully(query, user)(_.queryId), user)
      oletus.files.find(_.contains(KoskiSpecificMockOppijat.markkanen.oid)) shouldBe None

      val mitätöidyt = waitForCompletion(addQuerySuccessfully(query.copy(mitätöidyt = Some(true)), user)(_.queryId), user)
      val markkasenTiedosto = mitätöidyt.files.find(_.contains(KoskiSpecificMockOppijat.markkanen.oid))
      markkasenTiedosto shouldBe defined
      opiskeluoikeusOidit(markkasenTiedosto.get, user) should equal(List(mitätöitySisältyvä.oid.get))
      mitätöidyt.files.find(_.contains(KoskiSpecificMockOppijat.eerola.oid)) shouldBe None
    }

    "Audit-lokin hakuehdoissa on muuttunutJälkeen kellonaikoineen ja mitätöidyt" in {
      AuditLogTester.clearMessages()
      val user = MockUsers.helsinkiKatselija
      val kysely = query.copy(mitätöidyt = Some(true), muuttunutJälkeen = Some(LocalDateTime.of(2020, 1, 1, 12, 30, 15)))
      waitForCompletion(addQuerySuccessfully(kysely, user)(_.queryId), user)

      val auditViesti = AuditLogTester.getLogMessages.map(JsonMethods.parse(_)).find(m =>
        (m \ "operation").extract[String] == "SISALTYVAT_OPISKELUOIKEUDET_KATSOMINEN" &&
          (m \ "target" \ "oppijaHenkiloOid").extractOpt[String].contains(KoskiSpecificMockOppijat.markkanen.oid)
      )
      auditViesti shouldBe defined
      (auditViesti.get \ "target" \ "hakuEhto").extract[String] shouldBe
        s"alkanutAikaisintaan=2020-01-01&mitätöidyt=true&muuttunutJälkeen=2020-01-01T12:30:15&organisaatio=${MockOrganisaatiot.helsinginKaupunki}"
    }

    "CSV" - {
      val csvQuery = MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv(
        alkanutAikaisintaan = LocalDate.of(2020, 1, 1),
      )

      def opiskeluoikeusCsv(files: List[String], user: UserWithPassword): String = {
        val tiedosto = files.find(_.endsWith("/opiskeluoikeus.csv"))
        tiedosto shouldBe defined
        verifyResultAndContent(tiedosto.get, user)(body)
      }

      "Palauttaa sisältyvät opiskeluoikeudet raportointikannan muodossa ja kirjaa ne oppijakohtaisesti audit-lokiin" in {
        AuditLogTester.clearMessages()
        val user = MockUsers.helsinkiKatselija
        val queryId = addQuerySuccessfully(csvQuery, user) { response =>
          response.query.asInstanceOf[MassaluovutusQuerySisaltyvatOpiskeluoikeudet].organisaatioOid should contain(MockOrganisaatiot.helsinginKaupunki)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        val rivit = opiskeluoikeusCsv(complete.files, user).linesIterator.toList
        val otsikot = rivit.head.split(",").map(_.stripPrefix("\"").stripSuffix("\"")).toList
        otsikot should contain("sisaltyy_opiskeluoikeuteen_oid")
        rivit.tail should have length 1
        rivit.tail.head should include(sisältyvä.oid.get)
        rivit.tail.head should include(sisältävä.oid.get)

        val auditViestit = AuditLogTester.getLogMessages.map(JsonMethods.parse(_))
        val auditViesti = auditViestit.find(m =>
          (m \ "operation").extract[String] == "SISALTYVAT_OPISKELUOIKEUDET_KATSOMINEN" &&
            (m \ "target" \ "oppijaHenkiloOid").extractOpt[String].contains(KoskiSpecificMockOppijat.eero.oid)
        )
        auditViesti shouldBe defined
        (auditViesti.get \ "target" \ "opiskeluoikeusOid").extract[String] shouldBe sisältyvä.oid.get
        (auditViesti.get \ "target" \ "massaluovutusId").extract[String] shouldBe queryId
        (auditViesti.get \ "target" \ "massaluovutusTiedosto").extractOpt[String] shouldBe None
        auditViestit.map(m => (m \ "operation").extract[String]) should not contain "OPISKELUOIKEUS_HAKU"
      }

      "Mitätöity sisältyvä opiskeluoikeus on mitätöityjen tiedostossa vain mitätöidyt-parametrilla" in {
        val user = MockUsers.helsinkiKatselija
        val oletus = waitForCompletion(addQuerySuccessfully(csvQuery, user)(_.queryId), user)
        oletus.files.find(_.endsWith("/mitatoity_opiskeluoikeus.csv")) shouldBe None

        val mitätöidyt = waitForCompletion(addQuerySuccessfully(csvQuery.copy(mitätöidyt = Some(true)), user)(_.queryId), user)
        val tiedosto = mitätöidyt.files.find(_.endsWith("/mitatoity_opiskeluoikeus.csv"))
        tiedosto shouldBe defined
        verifyResultAndContent(tiedosto.get, user)(body) should include(mitätöitySisältyvä.oid.get)
      }

      "Sisältyvän opiskeluoikeuden oma oppilaitos ei saa kyselyllä mitään" in {
        val user = MockUsers.omniaKatselija
        val complete = waitForCompletion(addQuerySuccessfully(csvQuery, user)(_.queryId), user)
        complete.files shouldBe empty
      }

      "Partitioitu kysely palauttaa tiedostot palasina" in {
        val user = MockUsers.helsinkiKatselija
        val complete = waitForCompletion(addQuerySuccessfully(csvQuery.copy(format = QueryFormat.csvPartition), user)(_.queryId), user)
        complete.files should not be empty
        complete.files.foreach(verifyResult(_, user))
      }

      "Linkitettyjen oidien opiskeluoikeudet tulevat tiedostoon ja audit-lokiin kerran" in {
        val masterinSisältävä = setupOppijaWithAndGetOpiskeluoikeus(makeOpiskeluoikeus(alkamispäivä = sisältävänAlkamispäivä), KoskiSpecificMockOppijat.master, MockUsers.stadinAmmattiopistoJaOppisopimuskeskusTallentaja)
        val masterinSisältyvä = createOpiskeluoikeus(
          KoskiSpecificMockOppijat.master,
          lisääTila(sisältyväOmniassa(masterinSisältävä, LocalDate.of(2023, 1, 1)), LocalDate.of(2023, 6, 1), ExampleData.opiskeluoikeusEronnut),
          user = MockUsers.omniaTallentaja,
        )
        val slavenSisältyvä = createOpiskeluoikeus(KoskiSpecificMockOppijat.slave.henkilö, sisältyväOmniassa(masterinSisältävä, LocalDate.of(2024, 1, 1)), user = MockUsers.omniaTallentaja)

        AuditLogTester.clearMessages()
        val user = MockUsers.helsinkiKatselija
        val complete = waitForCompletion(addQuerySuccessfully(csvQuery.copy(alkanutAikaisintaan = LocalDate.of(2023, 1, 1)), user)(_.queryId), user)

        val rivit = opiskeluoikeusCsv(complete.files, user).linesIterator.toList.tail
        rivit.count(_.contains(masterinSisältyvä.oid.get)) shouldBe 1
        rivit.count(_.contains(slavenSisältyvä.oid.get)) shouldBe 1

        val auditoidutOidit = AuditLogTester.getLogMessages.map(JsonMethods.parse(_))
          .filter(m =>
            (m \ "operation").extract[String] == "SISALTYVAT_OPISKELUOIKEUDET_KATSOMINEN" &&
              (m \ "target" \ "oppijaHenkiloOid").extractOpt[String].contains(KoskiSpecificMockOppijat.master.oid)
          )
          .flatMap(m => (m \ "target" \ "opiskeluoikeusOid").extract[String].split(","))
        auditoidutOidit should contain theSameElementsAs List(masterinSisältyvä.oid.get, slavenSisältyvä.oid.get)
      }
    }

    "Toisen käyttäjän kyselyä ei näe" in {
      val queryId = addQuerySuccessfully(query, MockUsers.helsinkiKatselija)(_.queryId)
      getQuery(queryId, MockUsers.omniaKatselija) {
        verifyResponseStatus(404, KoskiErrorCategory.notFound())
      }
    }
  }
}
