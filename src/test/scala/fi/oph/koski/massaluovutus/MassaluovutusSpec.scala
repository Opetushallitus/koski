package fi.oph.koski.massaluovutus

import fi.oph.koski.api.misc.OpiskeluoikeusTestMethodsAmmatillinen
import fi.oph.koski.db.PostgresDriverWithJsonSupport.api.actionBasedSQLInterpolation
import fi.oph.koski.db.QueryMethods
import fi.oph.koski.documentation.ExamplesPerusopetus
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.koskiuser.{KoskiSpecificSession, MockUser, MockUsers}
import fi.oph.koski.log.AuditLogTester
import fi.oph.koski.massaluovutus.luokallejaaneet.{MassaluovutusQueryLuokalleJaaneet, MassaluovutusQueryLuokalleJaaneetJson}
import fi.oph.koski.massaluovutus.organisaationopiskeluoikeudet.{MassaluovutusQueryOrganisaationOpiskeluoikeudet, MassaluovutusQueryOrganisaationOpiskeluoikeudetCsv, MassaluovutusQueryOrganisaationOpiskeluoikeudetJson, QueryOrganisaationOpiskeluoikeudetCsvDocumentation}
import fi.oph.koski.massaluovutus.paallekkaisetopiskeluoikeudet.MassaluovutusQueryPaallekkaisetOpiskeluoikeudet
import fi.oph.koski.massaluovutus.suorituspalvelu.{SuorituspalveluMuuttuneetJalkeenQuery, SuorituspalveluOppijaOidsQuery}
import fi.oph.koski.massaluovutus.valintalaskenta.ValintalaskentaQuery
import fi.oph.koski.massaluovutus.valpas.oppivelvolliset.ValpasOppivelvollisetQuery
import fi.oph.koski.organisaatio.MockOrganisaatiot
import fi.oph.koski.schema.{KoskeenTallennettavaOpiskeluoikeus, LocalizedString, OpiskeluoikeudenTyyppi, PerusopetuksenVuosiluokanSuoritus}
import fi.oph.koski.util.Wait
import fi.oph.koski.valpas.valpasuser.ValpasMockUsers
import fi.oph.koski.KoskiApplicationForTests
import fi.oph.koski.raportit.RaportitService
import fi.oph.scalaschema.Serializer.format
import org.json4s.jackson.JsonMethods
import org.json4s.{JArray, JInt, JNothing, JObject, JValue}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.{BeforeAndAfterAll, BeforeAndAfterEach}

import java.nio.charset.StandardCharsets
import java.sql.Timestamp
import java.time.{LocalDate, LocalDateTime}
import java.util.UUID

class MassaluovutusSpec extends AnyFreeSpec with MassaluovutusTestMethods with Matchers with BeforeAndAfterAll with BeforeAndAfterEach with OpiskeluoikeusTestMethodsAmmatillinen {
  override def body: String = new String(response.bodyBytes, StandardCharsets.UTF_8)

  override protected def beforeAll(): Unit = {
    super.beforeAll()
    resetFixtures()
  }

  override protected def afterEach(): Unit = {
    super.afterEach()
    Wait.until { !app.massaluovutusService.hasWork }
    app.massaluovutusService.truncate()
  }

  "Kyselyiden skedulointi" - {
    val user = defaultUser
    implicit val session: KoskiSpecificSession = user.toKoskiSpecificSession(app.käyttöoikeusRepository)

    def createRunningQuery(worker: String) =
      RunningQuery(
        queryId = UUID.randomUUID().toString,
        userOid = user.oid,
        query = QueryOrganisaationOpiskeluoikeudetCsvDocumentation.example,
        createdAt = LocalDateTime.now().minusMinutes(1),
        startedAt = LocalDateTime.now(),
        worker = worker,
        resultFiles = List.empty,
        session = StorableSession(user).toJson,
        meta = None,
        progress = None,
      )

    "Jonosta otetaan ensin tärkein kysely ja saman prioriteetin sisällä vanhin" in {
      withoutRunningQueryScheduler {
        val repository = new QueryRepository(
          db = app.masterDatabase.db,
          workerId = "test-worker",
          extractor = app.validatingAndResolvingExtractor,
        )

        def lisääJonoon(query: MassaluovutusQueryParameters, ikäSekunteina: Long) = {
          val pending = PendingQuery(
            queryId = UUID.randomUUID().toString,
            userOid = user.oid,
            query = query,
            createdAt = LocalDateTime.now().minusSeconds(ikäSekunteina),
            session = StorableSession(user).toJson,
            meta = None,
          )
          app.massaluovutusService.addRaw(pending)
          pending
        }

        val normaaliKysely = MassaluovutusQueryOrganisaationOpiskeluoikeudetCsv(
          alkanutAikaisintaan = LocalDate.of(2000, 1, 1),
        )
        val tärkeäKysely = ValintalaskentaQuery(
          rajapäivä = LocalDate.now(),
          oppijaOids = List(KoskiSpecificMockOppijat.ammattilainen.oid),
        )

        val normaaliVanha = lisääJonoon(normaaliKysely, 300)
        val normaaliTuore = lisääJonoon(normaaliKysely, 60)
        val tärkeäTuore = lisääJonoon(tärkeäKysely, 60)

        repository.takeNext.map(_.queryId) should equal(Some(tärkeäTuore.queryId))
        repository.takeNext.map(_.queryId) should equal(Some(normaaliVanha.queryId))
        repository.takeNext.map(_.queryId) should equal(Some(normaaliTuore.queryId))
      }
    }

    "Orpo kysely vapautetaan takaisin jonoon" in {
      withoutRunningQueryScheduler {
        val orphanedQuery = createRunningQuery("dead-worker")

        app.massaluovutusService.addRaw(orphanedQuery)
        app.massaluovutusCleanupScheduler.trigger()

        val query = app.massaluovutusService.get(UUID.fromString(orphanedQuery.queryId))
        query.map(_.state) should equal(Right(QueryState.pending))
      }
    }

    "Toistuvasti orpoutuva kysely merkitään epäonnistuneeksi" in {
      val crashingQuery = createRunningQuery("dead-worker")
        .copy(meta = Some(QueryMeta(restarts = Some(List("1", "2", "3")))))

      app.massaluovutusService.addRaw(crashingQuery)
      app.massaluovutusCleanupScheduler.trigger()

      val query = app.massaluovutusService.get(UUID.fromString(crashingQuery.queryId))
      query.map(_.state) should equal(Right(QueryState.failed))
    }

    "Ajossa olevaa kyselyä ei vapauteta takaisin jonoon" in {
      withoutRunningQueryScheduler {
        // Huom! Aktiiviset workerit annetaan cleanupille suoraan: jaettua 'massaluovutus'-leasea
        // ei saa varata testissä, koska sovelluksen oma kyselyscheduler käyttää samoja slotteja.
        val activeWorker = "active-worker"
        val runningQuery = createRunningQuery(activeWorker)

        app.massaluovutusService.addRaw(runningQuery)
        app.massaluovutusService.cleanup(Seq(activeWorker))

        val query = app.massaluovutusService.get(UUID.fromString(runningQuery.queryId))
        query.map(_.state) should equal(Right(QueryState.running))
      }
    }
  }

  "Lisätiedot virhetilanteista" - {
    def createFailedQuery = FailedQuery(
        queryId = UUID.randomUUID().toString,
        userOid = MockUsers.tornioTallentaja.oid,
        query = MassaluovutusQueryOrganisaationOpiskeluoikeudetCsv(
          organisaatioOid = Some(MockOrganisaatiot.tornionKaupunki),
          alkanutAikaisintaan = LocalDate.of(2000, 1, 1),
        ),
        createdAt = LocalDateTime.now(),
        startedAt = LocalDateTime.now(),
        finishedAt = LocalDateTime.now(),
        worker = "ignore",
        resultFiles = List(),
        error = "Your proposed upload exceeds the maximum allowed size (Service: S3, Status Code: 400, Request ID: XYZ, Extended Request ID: xyz)",
        session = JObject(),
        meta = Some(QueryMeta(restarts = Some(List("1", "2", "3")))),
      )

    "Liian iso tulostiedosto palauttaa käyttäjälle vihjeen, mutta ei alkuperäistä virheilmoitusta" in {
      withoutRunningQueryScheduler {
        val failedQuery = createFailedQuery
        KoskiApplicationForTests.massaluovutusService.addRaw(failedQuery)
        getQuerySuccessfully(failedQuery.queryId, MockUsers.tornioTallentaja) { response =>
          val failResponse = response.asInstanceOf[FailedQueryResponse]
          failResponse.hint should equal(Some("Kyselystä syntyneen tulostiedoston koko kasvoi liian suureksi. Ehdotuksia kyselyn korjaamiseksi: rajaa kysely lyhyemmälle aikavälille; käytä tulostiedostojen ositusta asettalla format-kenttään text/x-csv-partition (kts. tarkemmat ohjeet http://localhost:7021/koski/dokumentaatio/rajapinnat/massaluovutus/koulutuksenjarjestajat)"))
          failResponse.error should equal(None)
        }
      }
    }

    "Pääkäyttäjä näkee epäonnistuneen kyselyn alkuperäisen virheilmoituksen" in {
      withoutRunningQueryScheduler {
        val failedQuery = createFailedQuery
        KoskiApplicationForTests.massaluovutusService.addRaw(failedQuery)
        getQuerySuccessfully(failedQuery.queryId, MockUsers.paakayttaja) { response =>
          val failResponse = response.asInstanceOf[FailedQueryResponse]
          failResponse.error should equal(Some(failedQuery.error))
        }
      }
    }

    "Tuntemattomastakin virheestä annetaan käyttäjälle toimintaohje" in {
      withoutRunningQueryScheduler {
        val failedQuery = createFailedQuery.copy(error = "java.lang.RuntimeException: jokin meni pieleen")
        KoskiApplicationForTests.massaluovutusService.addRaw(failedQuery)
        getQuerySuccessfully(failedQuery.queryId, MockUsers.tornioTallentaja) { response =>
          val failResponse = response.asInstanceOf[FailedQueryResponse]
          failResponse.hint should equal(Some("Kyselyn suorittaminen epäonnistui, yritä uudelleen."))
          failResponse.error should equal(None)
        }
      }
    }
  }

  "Omien kyselyiden listaus" - {
    def createPendingQuery(user: MockUser, createdAt: LocalDateTime = LocalDateTime.now()) =
      PendingQuery(
        queryId = UUID.randomUUID().toString,
        userOid = user.oid,
        query = MassaluovutusQueryOrganisaationOpiskeluoikeudetCsv(
          alkanutAikaisintaan = LocalDate.of(2000, 1, 1),
        ),
        createdAt = createdAt,
        session = JObject(),
        meta = None,
      )

    "Palauttaa käyttäjän omat kyselyt" in {
      withoutRunningQueryScheduler {
        val query = createPendingQuery(MockUsers.tornioTallentaja)
        app.massaluovutusService.addRaw(query)

        getOmatKyselyt(MockUsers.tornioTallentaja) { kyselyt =>
          kyselyt.map(_.queryId) should equal(List(query.queryId))
        }
      }
    }

    "Ei palauta toisen käyttäjän kyselyitä edes pääkäyttäjälle" in {
      withoutRunningQueryScheduler {
        app.massaluovutusService.addRaw(createPendingQuery(MockUsers.tornioTallentaja))

        getOmatKyselyt(MockUsers.paakayttaja) { kyselyt =>
          kyselyt shouldBe empty
        }
      }
    }

    "Ei palauta kyselyitä, joiden tulostiedostot ovat jo vanhentuneet" in {
      withoutRunningQueryScheduler {
        val tuore = createPendingQuery(MockUsers.tornioTallentaja)
        val vanha = createPendingQuery(MockUsers.tornioTallentaja, LocalDateTime.now().minusDays(4))
        app.massaluovutusService.addRaw(tuore)
        app.massaluovutusService.addRaw(vanha)

        getOmatKyselyt(MockUsers.tornioTallentaja) { kyselyt =>
          kyselyt.map(_.queryId) should equal(List(tuore.queryId))
        }
      }
    }
  }

  "Valppaan kyselyä ei voi hakea Kosken massaluovutusrajapinnasta" in {
    withoutRunningQueryScheduler {
      val kysely = app.massaluovutusService.addRaw(PendingQuery(
        queryId = UUID.randomUUID().toString,
        userOid = ValpasMockUsers.valpasOphPääkäyttäjä.oid,
        query = ValpasOppivelvollisetQuery(kuntaOid = MockOrganisaatiot.helsinginKaupunki),
        createdAt = LocalDateTime.now(),
        session = JObject(),
        meta = None,
      ))
      getQuery(kysely.queryId, MockUsers.paakayttaja) {
        verifyResponseStatus(404, KoskiErrorCategory.notFound())
      }
    }
  }

  "Tulostiedoston lataus" - {
    val query = MassaluovutusQueryPaallekkaisetOpiskeluoikeudet(
      format = QueryFormat.csv,
      alku = LocalDate.of(2000, 1, 1),
      loppu = LocalDate.of(2020, 1, 1),
    )
    val tekijä = MockUsers.helsinkiKatselija

    def verifyLatausmerkintä(lataaja: MockUser, queryId: String, tiedosto: String): Unit =
      AuditLogTester.verifyLastAuditLogMessageForOperation(Map(
        "operation" -> "MASSALUOVUTUKSEN_LATAAMINEN",
        "user" -> Map("oid" -> lataaja.oid),
        "target" -> Map(
          "massaluovutusId" -> queryId,
          "massaluovutusTiedosto" -> tiedosto,
        ),
      ))

    "kirjataan auditlokiin lataajan nimissä, latasipa tiedoston kyselyn tekijä tai joku muu" in {
      val queryId = addQuerySuccessfully(query, tekijä)(_.queryId)
      val tiedosto = waitForCompletion(queryId, tekijä).files.head
      val tiedostonimi = tiedosto.split("/").last

      AuditLogTester.clearMessages()
      verifyResult(tiedosto, tekijä)
      AuditLogTester.verifyOnlyAuditLogMessageForOperation(Map("operation" -> "MASSALUOVUTUKSEN_LATAAMINEN"))
      verifyLatausmerkintä(tekijä, queryId, tiedostonimi)

      verifyResult(tiedosto, MockUsers.paakayttaja)
      verifyLatausmerkintä(MockUsers.paakayttaja, queryId, tiedostonimi)
    }

    "muuta kuin kyselyn tulostiedostoa ei voi ladata, eikä yritystä kirjata lataukseksi" in {
      val queryId = addQuerySuccessfully(query, tekijä)(_.queryId)
      waitForCompletion(queryId, tekijä)

      AuditLogTester.clearMessages()
      getResult(s"api/massaluovutus/$queryId/tuntematon.csv", tekijä) {
        verifyResponseStatus(404, KoskiErrorCategory.notFound())
      }
      AuditLogTester.verifyNoAuditLogMessagesForOperation("MASSALUOVUTUKSEN_LATAAMINEN")
    }
  }

  "Toisen käyttäjän kysely" - {
    val query = SuorituspalveluMuuttuneetJalkeenQuery(muuttuneetJälkeen = LocalDateTime.now().plusHours(1))

    "näkyy OPH:n käyttäjälle, joka saisi tehdä saman kyselyn" in {
      withoutRunningQueryScheduler {
        val queryId = addQuerySuccessfully(query, MockUsers.paakayttaja)(_.queryId)
        getQuery(queryId, MockUsers.ophkatselija) {
          verifyResponseStatusOk()
        }
        addQuerySuccessfully(query, MockUsers.ophkatselija)(_.queryId) should equal(queryId)
      }
    }

    "ei näy OPH:n käyttäjälle, joka ei saisi tehdä samaa kyselyä" in {
      withoutRunningQueryScheduler {
        val queryId = addQuerySuccessfully(query, MockUsers.paakayttaja)(_.queryId)
        getQuery(queryId, MockUsers.viranomainen) {
          verifyResponseStatus(404, KoskiErrorCategory.notFound())
        }
        addQuery(query, MockUsers.viranomainen) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }
    }
  }

  "Organisaation opiskeluoikeudet" - {
    "JSON" - {
      val query = MassaluovutusQueryOrganisaationOpiskeluoikeudetJson(
        alkanutAikaisintaan = LocalDate.of(2020, 1, 1),
      )

      "Ei onnistu väärän organisaation tietoihin" in {
        addQuery(query.withOrganisaatioOid(MockOrganisaatiot.jyväskylänNormaalikoulu), MockUsers.helsinkiKatselija) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Ei onnistu, jos organisaatiota ei ole annettu, eikä sitä voida päätellä yksiselitteisesti" in {
        addQuery(query, MockUsers.kahdenOrganisaatioPalvelukäyttäjä) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.massaluovutus.eiYksiselitteinenOrganisaatio())
        }
      }

      "Ei onnistu ilman oikeuksia sensitiivisen datan lukemiseen" in {
        addQuery(query.withOrganisaatioOid(MockOrganisaatiot.jyväskylänNormaalikoulu), MockUsers.tallentajaEiLuottamuksellinen) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Ei onnistu OPH:n katselijalle ilman luottamuksellisten tietojen oikeutta" in {
        addQuery(query.withOrganisaatioOid(MockOrganisaatiot.jyväskylänNormaalikoulu), MockUsers.viranomainen) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Luottamuksellisten tietojen oikeus muussa organisaatiossa ei riitä" in {
        addQuery(query.withOrganisaatioOid(MockOrganisaatiot.helsinginKaupunki), MockUsers.helsinkiIlmanLuottamuksellisiaTietoja) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Kysely onnistuu ja palauttaa oikeat tiedostot" in {
        AuditLogTester.clearMessages()
        val user = MockUsers.helsinkiKatselija
        val queryId = addQuerySuccessfully(query, user) { response =>
          response.status should equal(QueryState.pending)
          response.query.asInstanceOf[MassaluovutusQueryOrganisaationOpiskeluoikeudet].organisaatioOid should contain(MockOrganisaatiot.helsinginKaupunki)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        // 28, ei 29: Jyväskylän yliopiston esiopetus Jyväskylän normaalikoulussa ei kuulu
        // Helsingin piiriin, vaikka koulu onkin Helsingin ostopalveluyksikkö.
        // Ks. "Ostopalveluyksiköstä palautetaan vain ostajan omat opiskeluoikeudet".
        complete.files should have length 28
        complete.files.foreach(verifyResult(_, user))

        AuditLogTester.verifyLastAuditLogMessageForOperation(Map(
          "operation" -> "OPISKELUOIKEUS_HAKU",
          "target" -> Map(
            "hakuEhto" -> "alkanutAikaisintaan=2020-01-01&organisaatio=1.2.246.562.10.346830761110",
            "massaluovutusId" -> queryId,
          ),
        ))
      }

      // Helsingillä on ostopalveluna hankittua esiopetusta Jyväskylän normaalikoulussa, joten
      // koulu on mukana organisaationAlaisetOrganisaatiot-piirissä, vaikka se kuuluu Jyväskylän
      // yliopistolle. Piiriin kuuluvat kuitenkin vain Helsingin omat opiskeluoikeudet: koulun
      // oman koulutustoimijan tietueisiin ei ole lukuoikeutta.
      "Ostopalveluyksiköstä palautetaan vain ostajan omat opiskeluoikeudet" in {
        val user = MockUsers.helsinkiKatselija
        val queryId = addQuerySuccessfully(query, user)(_.queryId)
        val complete = waitForCompletion(queryId, user)

        // Helsingin oma ostopalveluesiopetus samassa koulussa on edelleen mukana.
        complete.files.find(_.contains(KoskiSpecificMockOppijat.eskari.oid)) shouldBe defined

        // Jyväskylän yliopiston esiopetus samassa koulussa ei ole: oppijalla ei ole muita
        // Helsingin piiriin kuuluvia opiskeluoikeuksia, joten tiedostoa ei synny lainkaan.
        complete.files.find(_.contains(KoskiSpecificMockOppijat.esikoululainen2025.oid)) shouldBe None

        // Oppija, jolla on sekä Helsingin ammatillinen että Jyväskylän yliopiston lukio-
        // opiskeluoikeus samassa koulussa: tiedosto syntyy, mutta vain omasta tietueesta.
        val osittain = complete.files.find(_.contains(KoskiSpecificMockOppijat.maksuttomuuttaPidennetty2.oid))
        osittain shouldBe defined
        verifyResultAndContent(osittain.get, user) {
          val koulutusmuodot = (JsonMethods.parse(body) \ "opiskeluoikeudet")
            .asInstanceOf[JArray].arr
            .map(oo => (oo \ "tyyppi" \ "koodiarvo").extract[String])
          koulutusmuodot should contain("ammatillinenkoulutus")
          koulutusmuodot should not contain "lukiokoulutus"
        }
      }

      "JSON-tulostiedostoihin sisältyy linkitetytOidit ja henkilö.oid on master oid" in {
        val user = MockUsers.helsinkiKatselija
        val queryId = addQuerySuccessfully(query, user)(_.queryId)
        val complete = waitForCompletion(queryId, user)

        complete.files should not be empty
        verifyResultAndContent(complete.files.head, user) {
          val json = JsonMethods.parse(body)
          val oid = (json \ "henkilö" \ "oid").extract[String]
          oid should not be empty
          val linkitetytOidit = (json \ "linkitetytOidit").extract[List[String]]
          linkitetytOidit shouldBe a[List[_]]
        }
      }

      "Master/slave -yhdistys: slave-oidin opiskeluoikeudet ryhmitellään masterin alle" in {
        val user = MockUsers.paakayttaja
        val slaveHenkilö = KoskiSpecificMockOppijat.slave.henkilö

        val slaveOoOid = createOrUpdate(slaveHenkilö, makeOpiskeluoikeus(alkamispäivä = LocalDate.of(2020, 1, 1))).oid.get

        val queryId = addQuerySuccessfully(
          MassaluovutusQueryOrganisaationOpiskeluoikeudetJson(
            alkanutAikaisintaan = LocalDate.of(2020, 1, 1),
            organisaatioOid = Some(MockOrganisaatiot.helsinginKaupunki),
          ), user
        )(_.queryId)
        val complete = waitForCompletion(queryId, user)

        val masterOid = KoskiSpecificMockOppijat.master.oid
        val slaveOid = slaveHenkilö.oid

        // Slave OID:lla ei pitäisi olla omaa tiedostoa
        complete.files.find(_.contains(slaveOid)) shouldBe None

        // Master OID:n tiedostosta löytyy slave:n opiskeluoikeudet
        val masterFile = complete.files.find(_.contains(masterOid))
        masterFile shouldBe defined

        verifyResultAndContent(masterFile.get, user) {
          val json = JsonMethods.parse(body)
          (json \ "henkilö" \ "oid").extract[String] should equal(masterOid)
          (json \ "linkitetytOidit").extract[List[String]] should contain(slaveOid)
          (json \ "opiskeluoikeudet").asInstanceOf[JArray].arr should not be empty
          (json \ "opiskeluoikeudet").asInstanceOf[JArray].arr.map(oo => (oo \ "oid").extract[String]) should contain(slaveOoOid)
        }
      }

      "Toisen käyttäjän kyselyn tietoja ei voi hakea" in {
        val queryId = addQuerySuccessfully(query, MockUsers.helsinkiKatselija)(_.queryId)
        getQuery(queryId, MockUsers.jyväskylänKatselijaEsiopetus) {
          verifyResponseStatus(404, KoskiErrorCategory.notFound())
        }
      }

      "OPH:n katselija ilman luottamuksellisten tietojen oikeutta ei näe toisen käyttäjän kyselyä" in {
        val queryId = addQuerySuccessfully(query, MockUsers.helsinkiKatselija)(_.queryId)
        getQuery(queryId, MockUsers.viranomainen) {
          verifyResponseStatus(404, KoskiErrorCategory.notFound())
        }
      }

      "Esiopetuksen lukuoikeuksilla saa vain esiopetuksen opiskeluoikeudet" in {
        val user = MockUsers.esiopetusTallentaja
        val queryId = addQuerySuccessfully(query, user) { response =>
          response.status should equal(QueryState.pending)
          response.query.asInstanceOf[MassaluovutusQueryOrganisaationOpiskeluoikeudet].organisaatioOid should contain(MockOrganisaatiot.helsinginKaupunki)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        // Vain Helsingin oma ostopalveluesiopetus. Aiemmin tässä oli 2, koska mukaan tuli myös
        // Jyväskylän yliopiston esiopetus Helsingin ostopalveluyksiköstä.
        complete.files should have length 1
      }

      "Esiopetuksen lukuoikeuksilla saa vain esiopetuksen opiskeluoikeudet, vaikka toisessa oppilaitoksessa on oikeus kaikkiin koulutusmuotoihin" in {
        val user = MockUsers.helsinkiEsiopetusTallentajaJaNormaalikoulunKatselija
        val queryId = addQuerySuccessfully(query.withOrganisaatioOid(MockOrganisaatiot.helsinginKaupunki), user)(_.queryId)
        val complete = waitForCompletion(queryId, user)
        complete.files should have length 1
      }

      "Koulutusmuotoa ei voi pyytää, jos siihen on oikeus vain toisessa oppilaitoksessa" in {
        val koulutusmuodonKysely = query.copy(organisaatioOid = Some(MockOrganisaatiot.helsinginKaupunki), koulutusmuoto = Some("perusopetus"))
        addQuery(koulutusmuodonKysely, MockUsers.helsinkiEsiopetusTallentajaJaNormaalikoulunKatselija) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Päätason suoritukseen rajatulla oikeudella saa vain sen päätason suorituksen opiskeluoikeudet" - {
        val stadinQuery = MassaluovutusQueryOrganisaationOpiskeluoikeudetJson(
          organisaatioOid = Some(MockOrganisaatiot.stadinAmmattiopisto),
          alkanutAikaisintaan = LocalDate.of(2000, 1, 1),
        )

        def päätasonSuoritustenTyypit(user: MockUser, query: MassaluovutusQueryOrganisaationOpiskeluoikeudetJson): List[String] = {
          val queryId = addQuerySuccessfully(query, user)(_.queryId)
          val complete = waitForCompletion(queryId, user)
          complete.files.flatMap { file =>
            verifyResultAndContent(file, user) {
              (JsonMethods.parse(body) \ "opiskeluoikeudet" \ "suoritukset" \ "tyyppi" \ "koodiarvo").extract[List[String]]
            }
          }
        }

        "Rajaamattomalla oikeudella samasta organisaatiosta tulee muitakin ammatillisia suorituksia" in {
          päätasonSuoritustenTyypit(MockUsers.stadinAmmattiopistoKatselija, stadinQuery).distinct should contain allOf ("telma", "ammatillinentutkinto")
        }

        "Ilman koulutusmuotoa" in {
          päätasonSuoritustenTyypit(MockUsers.stadinTelma, stadinQuery).distinct should equal(List("telma"))
        }

        "Koulutusmuodolla" in {
          päätasonSuoritustenTyypit(MockUsers.stadinTelma, stadinQuery.copy(koulutusmuoto = Some("ammatillinenkoulutus"))).distinct should equal(List("telma"))
        }

        "Globaali, koulutusmuotoon rajattu lukuoikeus ei avaa muita koulutusmuotoja koulutusmuotoparametrilla" in {
          val query = MassaluovutusQueryOrganisaationOpiskeluoikeudetJson(
            organisaatioOid = Some(MockOrganisaatiot.jyväskylänNormaalikoulu),
            alkanutAikaisintaan = LocalDate.of(2000, 1, 1),
            koulutusmuoto = Some("perusopetus"),
          )
          päätasonSuoritustenTyypit(MockUsers.paakayttaja, query) should not be empty
          päätasonSuoritustenTyypit(MockUsers.ophLukioKatselija, query) shouldBe empty
        }
      }
    }

    "CSV" - {
      val query = MassaluovutusQueryOrganisaationOpiskeluoikeudetCsv(
        alkanutAikaisintaan = LocalDate.of(2020, 1, 1),
      )

      "Ei onnistu väärän organisaation tietoihin" in {
        addQuery(query.withOrganisaatioOid(MockOrganisaatiot.jyväskylänNormaalikoulu), MockUsers.helsinkiKatselija) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Ei onnistu OPH:n katselijalle ilman luottamuksellisten tietojen oikeutta" in {
        addQuery(query.withOrganisaatioOid(MockOrganisaatiot.jyväskylänNormaalikoulu), MockUsers.viranomainen) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Luottamuksellisten tietojen oikeus muussa organisaatiossa ei riitä" in {
        addQuery(query.withOrganisaatioOid(MockOrganisaatiot.helsinginKaupunki), MockUsers.helsinkiIlmanLuottamuksellisiaTietoja) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Ei onnistu, jos organisaatiota ei ole annettu, eikä sitä voida päätellä yksiselitteisesti" in {
        addQuery(query, MockUsers.kahdenOrganisaatioPalvelukäyttäjä) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.massaluovutus.eiYksiselitteinenOrganisaatio())
        }
      }

      "Kysely onnistuu ja palauttaa oikeat tiedostot" in {
        AuditLogTester.clearMessages()
        val user = MockUsers.helsinkiKatselija
        val queryId = addQuerySuccessfully(query, user) { response =>
          response.status should equal(QueryState.pending)
          response.query.asInstanceOf[MassaluovutusQueryOrganisaationOpiskeluoikeudet].organisaatioOid should contain(MockOrganisaatiot.helsinginKaupunki)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        complete.files should have length 5
        complete.files.foreach(verifyResult(_, user))

        AuditLogTester.verifyLastAuditLogMessageForOperation(Map(
          "operation" -> "OPISKELUOIKEUS_HAKU",
          "target" -> Map(
            "hakuEhto" -> "alkanutAikaisintaan=2020-01-01&organisaatio=1.2.246.562.10.346830761110",
            "massaluovutusId" -> queryId,
          ),
        ))
      }

      "Toisen käyttäjän kyselyn tietoja ei voi hakea" in {
        val queryId = addQuerySuccessfully(query, MockUsers.helsinkiKatselija)(_.queryId)
        getQuery(queryId, MockUsers.jyväskylänKatselijaEsiopetus) {
          verifyResponseStatus(404, KoskiErrorCategory.notFound())
        }
      }

      "Esiopetuksen lukuoikeuksilla saa vain esiopetuksen opiskeluoikeudet" in {
        val user = MockUsers.esiopetusTallentaja
        val queryId = addQuerySuccessfully(query, user) { response =>
          response.status should equal(QueryState.pending)
          response.query.asInstanceOf[MassaluovutusQueryOrganisaationOpiskeluoikeudet].organisaatioOid should contain(MockOrganisaatiot.helsinginKaupunki)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        complete.files should have length 3
        complete.files.foreach(verifyResult(_, user))
      }

      "Partitioitu kysely palauttaa oikean määrän tiedostoja" in {
        val user = MockUsers.helsinkiKatselija
        val partitionedQuery = query.copy(format = QueryFormat.csvPartition)
        val queryId = addQuerySuccessfully(partitionedQuery, user) { response =>
          response.status should equal(QueryState.pending)
          response.query.asInstanceOf[MassaluovutusQueryOrganisaationOpiskeluoikeudet].organisaatioOid should contain(MockOrganisaatiot.helsinginKaupunki)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        // 20, ei 21: yksi partitiotiedosto vähemmän, kun ostopalveluyksikön vieras
        // esiopetuksen opiskeluoikeus ei enää kuulu piiriin.
        complete.files should have length 20
        complete.files.foreach(verifyResult(_, user))
      }

      "Osasuorituksia ei palauteta, jos niistä ollaan opt-outattu" in {
        val user = MockUsers.helsinkiKatselija
        val eiOsasuorituksiaQuery = query.copy(eiOsasuorituksia = Some(true))
        val queryId = addQuerySuccessfully(eiOsasuorituksiaQuery, user) { response =>
          response.status should equal(QueryState.pending)
          response.query.asInstanceOf[MassaluovutusQueryOrganisaationOpiskeluoikeudet].organisaatioOid should contain(MockOrganisaatiot.helsinginKaupunki)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        complete.files.filter(_.contains("osasuoritus")) should equal(List.empty)
        complete.files.filter(_.contains("aikajakso")) should have length 2
      }

      "Aikajaksoja ei palauteta, jos niistä ollaan opt-outattu" in {
        val user = MockUsers.helsinkiKatselija
        val eiAikajaksojaQuery = query.copy(eiAikajaksoja = Some(true))
        val queryId = addQuerySuccessfully(eiAikajaksojaQuery, user) { response =>
          response.status should equal(QueryState.pending)
          response.query.asInstanceOf[MassaluovutusQueryOrganisaationOpiskeluoikeudet].organisaatioOid should contain(MockOrganisaatiot.helsinginKaupunki)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        complete.files.filter(_.contains("aikajakso")) should equal(List.empty)
        complete.files.filter(_.contains("osasuoritus")) should have length 1
      }
    }
  }

  "Päällekkäiset opiskeluoikeudet" - {
    "CSV" - {
      val query = MassaluovutusQueryPaallekkaisetOpiskeluoikeudet(
        format = QueryFormat.csv,
        alku = LocalDate.of(2000, 1, 1),
        loppu = LocalDate.of(2020, 1, 1),
      )

      "Ei onnistu väärän organisaation tietoihin" in {
        addQuery(query.copy(organisaatioOid = Some(MockOrganisaatiot.jyväskylänNormaalikoulu)), MockUsers.helsinkiKatselija) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Ei onnistu, jos organisaatiota ei ole annettu, eikä sitä voida päätellä yksiselitteisesti" in {
        addQuery(query, MockUsers.kahdenOrganisaatioPalvelukäyttäjä) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.massaluovutus.eiYksiselitteinenOrganisaatio())
        }
      }

      "Kysely onnistuu ja palauttaa oikeat tiedostot" in {
        AuditLogTester.clearMessages()
        val user = MockUsers.helsinkiKatselija
        val queryId = addQuerySuccessfully(query, user) { response =>
          response.status should equal(QueryState.pending)
          response.query.asInstanceOf[MassaluovutusQueryPaallekkaisetOpiskeluoikeudet].organisaatioOid should contain(MockOrganisaatiot.helsinginKaupunki)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        complete.files should have length 1
        complete.files.foreach(verifyResult(_, user))

        AuditLogTester.verifyLastAuditLogMessageForOperation(Map(
          "operation" -> "OPISKELUOIKEUS_RAPORTTI",
          "target" -> Map(
            "hakuEhto" -> "alku=2000-01-01&lang=fi&loppu=2020-01-01&oppilaitosOid=1.2.246.562.10.346830761110&raportti=paallekkaisetopiskeluoikeudet",
            "massaluovutusId" -> queryId,
          ),
        ))
      }

      "Toisen käyttäjän kyselyn tietoja ei voi hakea" in {
        val queryId = addQuerySuccessfully(query, MockUsers.helsinkiKatselija)(_.queryId)
        getQuery(queryId, MockUsers.jyväskylänKatselijaEsiopetus) {
          verifyResponseStatus(404, KoskiErrorCategory.notFound())
        }
      }
    }

    "Spreadsheet" - {
      val query = MassaluovutusQueryPaallekkaisetOpiskeluoikeudet(
        format = QueryFormat.xlsx,
        alku = LocalDate.of(2000, 1, 1),
        loppu = LocalDate.of(2020, 1, 1),
      )

      "Kysely onnistuu ja palauttaa oikeat tiedostot" in {
        val user = MockUsers.helsinkiKatselija
        val queryId = addQuerySuccessfully(query, user) { response =>
          response.status should equal(QueryState.pending)
          response.query.asInstanceOf[MassaluovutusQueryPaallekkaisetOpiskeluoikeudet].organisaatioOid should contain(MockOrganisaatiot.helsinginKaupunki)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        complete.files should have length 1
        complete.files.foreach(verifyResult(_, user))

        val raportitService = new RaportitService(app)
        complete.sourceDataUpdatedAt.map(_.toLocalDateTime) should equal(Some(raportitService.viimeisinOpiskeluoikeuspäivitystenVastaanottoaika))
      }
    }
  }

  "Valintalaskenta" - {
    val user = MockUsers.paakayttaja
    val ammattikoululainen = "1.2.246.562.24.00000000001"
    val olematon = "1.2.246.562.25.1010101010101"

    def getQuery(oid: String, rajapäivä: LocalDate = LocalDate.now()) =  ValintalaskentaQuery(
      rajapäivä = rajapäivä,
      oppijaOids = List(oid)
    )

    "Käyttöoikeudet" - {
      "Kyselyä voi käyttää oph-palvelukäyttäjänä" in {
        addQuerySuccessfully(getQuery(ammattikoululainen), MockUsers.ophkatselija) {
          _.status should equal(QueryState.pending)
        }
      }

      "Kyselyä ei voi käyttää OPH:n katselijana ilman luottamuksellisten tietojen oikeutta" in {
        addQuery(getQuery(ammattikoululainen), MockUsers.viranomainen) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }
    }

    "Kysely ei palauta vastausta, jos oppijasta ei ole tietoja" in {
      val queryId = addQuerySuccessfully(getQuery(olematon), user)(_.queryId)
      val complete = waitForCompletion(queryId, user)
      complete.files should have length 0
    }

    "Kysely hakee viimeisimmän opiskeluoikeusversion" in {
      val queryId = addQuerySuccessfully(getQuery(ammattikoululainen), user) { response =>
        response.status should equal(QueryState.pending)
        response.query.asInstanceOf[ValintalaskentaQuery].koulutusmuoto should equal(Some("ammatillinenkoulutus"))
        response.queryId
      }
      val complete = waitForCompletion(queryId, user)

      complete.files should have length 1
      complete.files.foreach(verifyResult(_, user))
    }

    "Kyselystä jää oppijakohtainen audit log -merkintä, jossa on kysely ja tulostiedosto" in {
      AuditLogTester.clearMessages()
      val queryId = addQuerySuccessfully(getQuery(ammattikoululainen), user)(_.queryId)
      val complete = waitForCompletion(queryId, user)

      complete.files.map(_.split("/").last) should equal(List(s"$ammattikoululainen.json"))
      AuditLogTester.verifyOnlyAuditLogMessageForOperation(Map(
        "operation" -> "VALINTAPALVELU_OPISKELUOIKEUS_HAKU",
        "target" -> Map(
          "oppijaHenkiloOid" -> ammattikoululainen,
          "massaluovutusId" -> queryId,
          "massaluovutusTiedosto" -> s"$ammattikoululainen.json",
        ),
      ))
    }

    "Kysely hakee opiskeluoikeusversion historiasta" in {
      val db = KoskiApplicationForTests.masterDatabase.db
      val id = QueryMethods.runDbSync(db, sql"""
        UPDATE opiskeluoikeus
        SET versionumero = 2
        WHERE oppija_oid = '1.2.246.562.24.00000000001'
          AND koulutusmuoto = 'ammatillinenkoulutus'
        RETURNING id
      """.as[Int]).head

      QueryMethods.runDbSync(db, sql"""
        INSERT INTO opiskeluoikeushistoria
          ("opiskeluoikeus_id", "aikaleima", "kayttaja_oid", "muutos", "versionumero")
          VALUES(
            $id,
            ${Timestamp.valueOf(LocalDateTime.now().plusDays(1))},
            '1.2.246.562.10.00000000001',
            '[]',
            2
          )
      """.asUpdate)

      val queryId = addQuerySuccessfully(getQuery(ammattikoululainen), user) { response =>
        response.status should equal(QueryState.pending)
        response.query.asInstanceOf[ValintalaskentaQuery].koulutusmuoto should equal(Some("ammatillinenkoulutus"))
        response.queryId
      }
      val complete = waitForCompletion(queryId, user)

      complete.files should have length 1
      verifyResultAndContent(complete.files.head, user) {
        val json = JsonMethods.parse(body)
        (json \ "opiskeluoikeudet")(0) \ "versionumero" should equal(JInt(1))
      }
    }

    "Kysely ei palauta opiskeluoikeutta, jos rajapäivä on sitä ennen" in {
      val eilen = LocalDate.now().minusDays(1)
      val queryId = addQuerySuccessfully(getQuery(ammattikoululainen, eilen), user)(_.queryId)
      val complete = waitForCompletion(queryId, user)
      complete.files should have length 0
    }

    "Duplikaattioidit siivotaan kyselystä pois" in {
      val query = ValintalaskentaQuery(
        rajapäivä = LocalDate.now(),
        oppijaOids = List(ammattikoululainen, olematon, olematon, ammattikoululainen)
      )

      val storedQuery = addQuerySuccessfully(query, user) { response =>
        response.status should equal(QueryState.pending)
        response.query.asInstanceOf[ValintalaskentaQuery]
      }

      storedQuery.oppijaOids should equal(List(ammattikoululainen, olematon))
    }
  }

  "Suorituspalvelu" - {
    "Suorituspalvelukysely - aikarajan jälkeen muuttuneet" - {
      val user = MockUsers.paakayttaja

      def getQuery(muuttuneetJälkeen: LocalDateTime) = SuorituspalveluMuuttuneetJalkeenQuery(
        muuttuneetJälkeen = muuttuneetJälkeen
      )

      "Käyttöoikeudet ja logitus" - {
        val query = getQuery(LocalDateTime.now().plusHours(1))

        "Kyselyä voi käyttää pääkäyttäjänä" in {
          addQuerySuccessfully(query, MockUsers.paakayttaja) {
            _.status should equal(QueryState.pending)
          }
        }

        "Kyselyä voi käyttää oph-palvelukäyttäjänä" in {
          addQuerySuccessfully(query, MockUsers.ophkatselija) {
            _.status should equal(QueryState.pending)
          }
        }

        "Kyselyä ei voi käyttää OPH:n katselijana ilman luottamuksellisten tietojen oikeutta" in {
          addQuery(query, MockUsers.viranomainen) {
            verifyResponseStatus(403, KoskiErrorCategory.forbidden())
          }
        }

        "Kyselyä ei voi käyttää muuna palvelukäyttäjänä" in {
          addQuery(query, MockUsers.omniaPalvelukäyttäjä) {
            verifyResponseStatus(403, KoskiErrorCategory.forbidden())
          }
        }

        "Kyselyä ei voi tehdä, jos muuttuneetEnnen on ennen muuttuneetJälkeen-ajanhetkeä" in {
          val virheellinenQuery = SuorituspalveluMuuttuneetJalkeenQuery(
            muuttuneetJälkeen = LocalDateTime.now(),
            muuttuneetEnnen = Some(LocalDateTime.now().minusHours(1)),
          )
          addQuery(virheellinenQuery, MockUsers.paakayttaja) {
            verifyResponseStatus(400, KoskiErrorCategory.badRequest("Kyselyn muuttuneetEnnen-aika ei voi olla ennen muuttuneetJälkeen-aikaa"))
          }
        }

        "Kyselystä jää audit log -merkinnät" in {
          AuditLogTester.clearMessages()
          val queryId = addQuerySuccessfully(getQuery(LocalDateTime.now().minusHours(1)), user) { response =>
            response.status should equal(QueryState.pending)
            response.queryId
          }
          val complete = waitForCompletion(queryId, user)

          verifyResultAndContent(complete.files.last, user) {
            val json = JsonMethods.parse(body)
            val oos = json.asInstanceOf[JArray]
            oos.arr.map { v =>
              val oppijaOid = (v \ "oppijaOid").extract[String]
              val ooOidit = (v \ "opiskeluoikeudet").extract[List[JObject]].map(oo => (oo \ "oid").extract[String])
              val virheellisetOidit = (v \ "virheellisetOpiskeluoikeudet").extractOpt[List[JObject]].getOrElse(Nil).map(oo => (oo \ "oid").extract[String])
              (oppijaOid, (ooOidit ++ virheellisetOidit).mkString(","))
            }.last match {
              case (oppijaOid, opiskeluoikeusOidit) => AuditLogTester.verifyLastAuditLogMessageForOperation(Map(
                "operation" -> "SUORITUSPALVELU_OPISKELUOIKEUS_HAKU",
                "target" -> Map(
                  "oppijaHenkiloOid" -> oppijaOid,
                  "opiskeluoikeusOid" -> opiskeluoikeusOidit,
                  "massaluovutusId" -> queryId,
                  "massaluovutusTiedosto" -> complete.files.last.split("/").last,
                ),
              ))
            }
          }
        }
      }

      "Palautuneen datan filtteröinti" - {

        def getOpiskeluoikeudet(tyyppi: Option[String] = None): List[JValue] = {
          val query = getQuery(LocalDateTime.now().minusHours(1))
          val queryId = addQuerySuccessfully(query, user) { response =>
            response.status should equal(QueryState.pending)
            response.queryId
          }
          val complete = waitForCompletion(queryId, user)

          val jsonFiles = complete.files.map { file =>
            verifyResultAndContent(file, user) {
              JsonMethods.parse(body)
            }
          }

          val oos = jsonFiles.flatMap {
            case JArray(a) => a
            case _ => Nil
          }.map(_ \ "opiskeluoikeudet").flatMap {
            case JArray(a) => a
            case _ => Nil
          }
          tyyppi match {
            case Some(t) => oos.filter(oo => (oo \ "tyyppi" \ "koodiarvo").extractOpt[String].contains(t))
            case None => oos
          }
        }

        def getSuoritukset(ooTyyppi: Option[String] = None): List[JValue] =
          getOpiskeluoikeudet(ooTyyppi)
            .map(_ \ "suoritukset")
            .collect { case JArray(list) => list }
            .flatten

        def extractStrings(values: List[JValue], path: JValue => JValue): List[String] =
          values
            .flatMap(path(_).extractOpt[String])
            .distinct
            .sorted

        def tyyppi(v: JValue) = v \ "tyyppi" \ "koodiarvo"
        def suorituksenTunniste(v: JValue) = v \ "koulutusmoduuli" \ "tunniste" \ "koodiarvo"
        def osasuoritustenMäärä(v: JValue) = v \ "osasuoritukset" match {
          case JArray(list) => Some(list.size)
          case _ => None
        }
        def viimeisinTila(v: JValue) = v \ "tila" \ "opiskeluoikeusjaksot" \ "tila" \ "koodiarvo" match {
          case JArray(list) => list.last
          case _ => JNothing
        }

        "Sisältää kaikkia tuettuja suoritustyyppejä" in {
          extractStrings(
            getSuoritukset(),
            tyyppi
          ) should equal(List(
            "aikuistenperusopetuksenoppimaara",
            "ammatillinentutkinto",
            "ammatillinentutkintoosittainen",
            "diatutkintovaihe",
            "ebtutkinto",
            "europeanschoolofhelsinkivuosiluokkasecondaryupper",
            "ibtutkinto",
            "internationalschooldiplomavuosiluokka",
            "lukionaineopinnot",
            "lukionoppiaineenoppimaara",
            "lukionoppimaara",
            "nuortenperusopetuksenoppiaineenoppimaara",
            "perusopetukseenvalmistavaopetus",
            "perusopetuksenoppiaineenoppimaara",
            "perusopetuksenoppimaara",
            "perusopetuksenvuosiluokka",
            "telma",
            "tuvakoulutuksensuoritus",
            "vstoppivelvollisillesuunnattukoulutus",
            "vstvapaatavoitteinenkoulutus"
          ))
        }

        "Sisältää mitätöityjä opiskeluoikeuksia" in {
          extractStrings(
            getOpiskeluoikeudet(),
            viimeisinTila
          ) should contain("mitatoity")
        }

        "Sisältää poistettuja opiskeluoikeuksia" in {
          val poistetutOpiskeluoikeudet = getOpiskeluoikeudet()
            .filter(v => (v \ "poistettu").extractOpt[Boolean].contains(true))

          poistetutOpiskeluoikeudet should not be empty

          poistetutOpiskeluoikeudet.foreach { oo =>
            (oo \ "oppijaOid") should not equal JNothing
            (oo \ "oid") should not equal JNothing
            (oo \ "versionumero") should not equal JNothing
            (oo \ "aikaleima") should not equal JNothing
          }
        }

        "Nuorten perusopetuksesta palautetaan perusopetuksen päättötodistus sekä 7., 8. ja 9. vuosiluokan suoritukset" in {
          extractStrings(
            getSuoritukset(Some("perusopetus")).filterNot(s => tyyppi(s).extract[String] == "nuortenperusopetuksenoppiaineenoppimaara"),
            suorituksenTunniste
          ) should equal(List(
            "201101", // Oppimäärän suoritus
            "7",  // Vuosiluokkien suoritukset
            "8",
            "9",
          ))
        }

        "Perusopetuksen suorituksille palautetaan oikea määrä osasuorituksia" in {
          val tunnisteetJaOsasuoritustenMäärät = getSuoritukset(Some("perusopetus"))
            .filterNot(s => tyyppi(s).extract[String] == "nuortenperusopetuksenoppiaineenoppimaara")
            .map(suoritus => suorituksenTunniste(suoritus).extract[String] -> osasuoritustenMäärä(suoritus))
            .sortBy(_._2.nonEmpty)
            .toMap

          tunnisteetJaOsasuoritustenMäärät("7") shouldBe None // 7. vuosiluokan suoritus
          tunnisteetJaOsasuoritustenMäärät("8") shouldBe None // 8. vuosiluokan suoritus
          tunnisteetJaOsasuoritustenMäärät("9") shouldBe None // 9. vuosiluokan suoritus, voi myös sisältää osasuorituksia
          tunnisteetJaOsasuoritustenMäärät("201101") shouldBe Some(23) // Oppimäärän suoritus
        }

        "Tutkintokoulutukseen valmentavan koulutuksen suorituksille palautetaan osasuoritukset ja niiden mahdolliset osasuoritukset" in {
          val tuvaSuoritukset = getSuoritukset(Some("tuva"))
          tuvaSuoritukset should not be empty

          // Päätason suorituksilla on osasuorituksia
          tuvaSuoritukset.foreach { suoritus =>
            osasuoritustenMäärä(suoritus) should not be None
          }

          // Valinnaisia osasuorituksia on olemassa
          val valinnaisetOsasuoritukset = tuvaSuoritukset
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))
            .filter(os => (os \ "koulutusmoduuli" \ "tunniste" \ "koodiarvo").extractOpt[String].contains("104"))
          valinnaisetOsasuoritukset.nonEmpty shouldBe true

          // Valinnaisilla osasuorituksilla on olemassa aliosasuorituksia
          valinnaisetOsasuoritukset.foreach(os =>
            osasuoritustenMäärä(os) should not be None
          )

          // Muun osan suorituksia on olemassa
          val muutOsasuoritukset = tuvaSuoritukset
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))
            .filter(os => !(os \ "koulutusmoduuli" \ "tunniste" \ "koodiarvo").extractOpt[String].contains("104"))
          muutOsasuoritukset.nonEmpty shouldBe true
        }

        "Ammatillisesta koulutuksesta palautetaan vain kokonainen ammatillinen tutkinto, osittainen ammatillinen tutkinto ja telma" in {
          extractStrings(
            getSuoritukset(Some("ammatillinenkoulutus")),
            tyyppi
          ) should equal(List(
            "ammatillinentutkinto",
            "ammatillinentutkintoosittainen",
            "telma"
          ))
        }

        "DIA-tutkinnon suoritukset palautetaan" in {
          extractStrings(
            getOpiskeluoikeudet(Some("diatutkinto")),
            viimeisinTila
          ) should equal(List(
            "lasna",
            "valmistunut"
          ))
        }

        "DIA-tutkinnoista palautetaan osasuoritukset ja alaosasuoritukset" in {
          val alaosasuoritukset = getSuoritukset(Some("diatutkinto"))
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))

          extractStrings(
            alaosasuoritukset,
            suorituksenTunniste
          ) should equal(List(
            "3",
            "4",
            "5",
            "6",
            "kirjallinenkoe",
          ))
        }

        "EB-tutkinnon suoritus palautetaan" in {
          extractStrings(
            getOpiskeluoikeudet(Some("ebtutkinto")),
            viimeisinTila
          ) should equal(List(
            "valmistunut"
          ))
        }

        "EB-tutkinnoista palautetaan osasuoritukset ja alaosasuoritukset" in {
          val alaosasuoritukset = getSuoritukset(Some("ebtutkinto"))
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))

          extractStrings(
            alaosasuoritukset,
            suorituksenTunniste
          ) should equal(List(
            "Final",
            "Oral",
            "Written"
          ))
        }

        "IB-tutkinnon suoritukset palautetaan" in {
          extractStrings(
            getOpiskeluoikeudet(Some("ibtutkinto")),
            viimeisinTila
          ) should equal(List(
            "lasna",
            "valmistunut"
          ))
        }

        "International School -opiskeluoikeuden suoritukset palautetaan" in {
          extractStrings(
            getOpiskeluoikeudet(Some("internationalschool")),
            viimeisinTila
          ) should equal(List(
            "lasna",
            "valmistunut"
          ))
        }

        "Lukion oppimäärän suorituksille palautetaan suorituskieli ja koulusivistyskieli" in {
          val opiskeluoikeudet = getOpiskeluoikeudet(Some("lukiokoulutus"))
          def oppimääränSuoritukset(oppijaOid: String): List[JObject] =
            opiskeluoikeudet
              .filter(oo => (oo \ "oppijaOid").extract[String] == oppijaOid)
              .flatMap(oo => (oo \ "suoritukset").extract[List[JObject]])
              .filter(s => tyyppi(s).extract[String] == "lukionoppimaara")
          def suorituskielet(oppijaOid: String): List[String] =
            oppimääränSuoritukset(oppijaOid)
              .map(s => (s \ "suorituskieli" \ "koodiarvo").extract[String])
          def koulusivistyskielet(oppijaOid: String): List[String] =
            oppimääränSuoritukset(oppijaOid)
              .flatMap(s => (s \ "koulusivistyskieli").extractOpt[List[JObject]].getOrElse(Nil))
              .map(kieli => (kieli \ "koodiarvo").extract[String])

          suorituskielet(KoskiSpecificMockOppijat.lukiolainen.oid) should equal(List("FI"))
          suorituskielet(KoskiSpecificMockOppijat.uusiLukio.oid) should equal(List("FI"))
          koulusivistyskielet(KoskiSpecificMockOppijat.lukiolainen.oid) should equal(List("FI"))
          koulusivistyskielet(KoskiSpecificMockOppijat.uusiLukio.oid) should equal(List("FI"))
        }

        "Oppivelvollisille suunnatun vapaan sivistystyön koulutuksen alaosasuorituksille palautetaan arviointi" in {
          val alaosasuoritukset = getOpiskeluoikeudet(Some("vapaansivistystyonkoulutus"))
            .filter(oo => (oo \ "oppijaOid").extract[String] == KoskiSpecificMockOppijat.vapaaSivistystyöOppivelvollinen.oid)
            .flatMap(oo => (oo \ "suoritukset").extract[List[JObject]])
            .filter(s => tyyppi(s).extract[String] == "vstoppivelvollisillesuunnattukoulutus")
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))

          extractStrings(alaosasuoritukset, tyyppi) should equal(List(
            "vstmuuallasuoritetutopinnot",
            "vstopintokokonaisuus",
          ))
          alaosasuoritukset.foreach { alaosasuoritus =>
            (alaosasuoritus \ "arviointi").extractOpt[List[JObject]].getOrElse(Nil)
              .map(arviointi => (arviointi \ "arvosana" \ "koodiarvo").extract[String]) should equal(List("Hyväksytty"))
          }
        }

        "European School of Helsinki -opiskeluoikeudesta palautetaan S7-vuosiluokka ja sen oppiaineiden A-, B- ja Preliminary-arvosanat mutta ei Year mark -arvosanoja" in {
          val suoritukset = getOpiskeluoikeudet(Some("europeanschoolofhelsinki"))
            .filter(oo => (oo \ "oppijaOid").extract[String] == KoskiSpecificMockOppijat.pelkkäESH.oid)
            .flatMap(oo => (oo \ "suoritukset").extract[List[JObject]])
          extractStrings(suoritukset, suorituksenTunniste) should equal(List("S7"))

          val oppiaineet = suoritukset.flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))
          def oppiaineenKomponentit(oppiaine: JValue): List[JObject] =
            (oppiaine \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil)
          val komponentitOppiaineittain = oppiaineet
            .map(oppiaine => suorituksenTunniste(oppiaine).extract[String] -> oppiaineenKomponentit(oppiaine).map(suorituksenTunniste(_).extract[String]).sorted)
            .toMap

          komponentitOppiaineittain("MA") should equal(List("A", "B", "Preliminary"))
          komponentitOppiaineittain("LA") shouldBe empty
          komponentitOppiaineittain("GRC") shouldBe empty

          val komponentit = oppiaineet.flatMap(oppiaineenKomponentit)
          extractStrings(komponentit, suorituksenTunniste) should equal(List("A", "B", "Preliminary"))

          val arvioinnit = komponentit.flatMap(k => (k \ "arviointi").extractOpt[List[JObject]].getOrElse(Nil))
          arvioinnit.length should equal(komponentit.length)
          arvioinnit.foreach { arviointi =>
            (arviointi \ "arvosana" \ "koodiarvo").extract[String] should equal("8.9")
            (arviointi \ "päivä") should not equal JNothing
            (arviointi \ "kuvaus") should equal(JNothing)
            (arviointi \ "arvioitsijat") should equal(JNothing)
          }
        }

        "Opiskeluoikeudet sisältävät versionumeron ja aikaleiman sekä opiskeluoikeuden alkamis- ja päättymispäivän" in {
          val oos = getOpiskeluoikeudet()
            .filterNot(v => (v \ "poistettu").extractOpt[Boolean].contains(true))
          oos should not be empty
          oos.foreach { oo =>
            (oo \ "versionumero") should not equal JNothing
            (oo \ "aikaleima") should not equal JNothing
            (oo \ "alkamispäivä") should not equal JNothing
          }
          oos.exists { oo =>
            (oo \ "päättymispäivä") != JNothing
          } shouldBe true
        }
      }

      "Palauttaa oppijan kaikki opiskeluoikeudet jos yksikin on muuttunut" in {
        val oppija = KoskiSpecificMockOppijat.moniaEriOpiskeluoikeuksia
        val oo = getOpiskeluoikeus(oppija.oid, "perusopetus")
        val muokattuOo = oo.withSuoritukset(oo.suoritukset.map {
          case p: PerusopetuksenVuosiluokanSuoritus => p.copy(todistuksellaNäkyvätLisätiedot = Some(LocalizedString.finnish("asd")))
          case s => s
        })
        createOrUpdate(oppija, muokattuOo)
        val tallennettuOo = getOpiskeluoikeus(muokattuOo.oid.get).asInstanceOf[KoskeenTallennettavaOpiskeluoikeus]

        val query = getQuery(tallennettuOo.aikaleima.get)
        val queryId = addQuerySuccessfully(query, user) { response =>
          response.status should equal(QueryState.pending)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        val jsonFiles = complete.files.map { file =>
          verifyResultAndContent(file, user) {
            JsonMethods.parse(body)
          }
        }
        val oppijat = jsonFiles.head.extract[Seq[JObject]]
        oppijat.length should equal(1)
        (oppijat.head \ "opiskeluoikeudet").extract[Seq[JObject]].length should equal(4)
      }

      "muuttuneetEnnen rajaa tuloksia aikaikkunan mukaan" in {
        val oppija = KoskiSpecificMockOppijat.moniaEriOpiskeluoikeuksia
        poistaOppijanOpiskeluoikeusDatat(oppija)
        val tallennettuOo = createOrUpdate(oppija, defaultOpiskeluoikeus)
        val aikaleima = tallennettuOo.aikaleima.get

        // Haku aikaikkunalla, joka sisältää opiskeluoikeuden aikaleiman, palauttaa oppijan
        val queryIdSisältyy = addQuerySuccessfully(
          SuorituspalveluMuuttuneetJalkeenQuery(
            muuttuneetJälkeen = aikaleima,
            muuttuneetEnnen = Some(aikaleima),
          ),
          user
        )(_.queryId)
        val completeSisältyy = waitForCompletion(queryIdSisältyy, user)
        val jsonFilesSisältyy = completeSisältyy.files.map { file =>
          verifyResultAndContent(file, user) {
            JsonMethods.parse(body)
          }
        }
        val oppijatSisältyy = jsonFilesSisältyy.head.extract[Seq[JObject]]
        oppijatSisältyy.length should equal(1)
        (oppijatSisältyy.head \ "oppijaOid").extract[String] should equal(oppija.oid)

        // Haku aikaikkunalla, jossa muuttuneetEnnen rajaa ulos opiskeluoikeuden aikaleiman
        val queryIdEiSisälly = addQuerySuccessfully(
          SuorituspalveluMuuttuneetJalkeenQuery(
            muuttuneetJälkeen = LocalDateTime.now().minusHours(1),
            muuttuneetEnnen = Some(aikaleima.minusSeconds(1)),
          ),
          user
        )(_.queryId)
        val completeEiSisälly = waitForCompletion(queryIdEiSisälly, user)

        val jsonFilesEiSisälly = completeEiSisälly.files.map { file =>
          verifyResultAndContent(file, user) {
            JsonMethods.parse(body)
          }
        }

        // Tulokset eivät sisällä muuttuneen opiskeluoikeuden oppijaa
        jsonFilesEiSisälly.foreach { jsonFile =>
          val oppijatJson = jsonFile.extract[Seq[JObject]]
          oppijatJson.foreach (oppijaJson => (oppijaJson \ "oppijaOid").extract[String] should not equal(oppija.oid))
        }
      }

      "Palauttaa myös master oid:n opiskeluoikeuden jos slave oid:n opiskeluoikeus on muuttunut" in {
        poistaOppijanOpiskeluoikeusDatat(KoskiSpecificMockOppijat.slave.henkilö)
        val tallennettuOo = createOrUpdate(KoskiSpecificMockOppijat.slave.henkilö, defaultOpiskeluoikeus)

        val query = getQuery(tallennettuOo.aikaleima.get)
        val queryId = addQuerySuccessfully(query, user) { response =>
          response.status should equal(QueryState.pending)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        val jsonFiles = complete.files.map { file =>
          verifyResultAndContent(file, user) {
            JsonMethods.parse(body)
          }
        }

        val oppijatJaOpiskeluoikeudenTyypit = (jsonFiles.head.extract[Seq[JObject]].head \ "opiskeluoikeudet")
          .extract[Seq[JObject]]
          .map(oo => (oo \ "oppijaOid").extract[String] -> (oo \ "tyyppi" \ "koodiarvo").extract[String])

        oppijatJaOpiskeluoikeudenTyypit should contain(
          KoskiSpecificMockOppijat.slave.henkilö.oid -> OpiskeluoikeudenTyyppi.ammatillinenkoulutus.koodiarvo
        )
        oppijatJaOpiskeluoikeudenTyypit should contain(
          KoskiSpecificMockOppijat.master.oid -> OpiskeluoikeudenTyyppi.perusopetus.koodiarvo
        )
      }
    }

    "Suorituspalvelukysely - oppija-oideilla hakeminen" - {
      val user = MockUsers.paakayttaja
      val oppijaOids = (1 to 200).map(i => "1.2.246.562.24.00000000%03d".format(i))

      def getQuery(oppijaOidit: Seq[String]) = SuorituspalveluOppijaOidsQuery(
        oppijaOids = oppijaOidit
      )

      "Käyttöoikeudet ja logitus" - {
        val query = getQuery(oppijaOids)

        "Kyselyä voi käyttää pääkäyttäjänä" in {
          addQuerySuccessfully(query, MockUsers.paakayttaja) {
            _.status should equal(QueryState.pending)
          }
        }

        "Kyselyä voi käyttää oph-palvelukäyttäjänä" in {
          addQuerySuccessfully(query, MockUsers.ophkatselija) {
            _.status should equal(QueryState.pending)
          }
        }

        "Kyselyä ei voi käyttää OPH:n katselijana ilman luottamuksellisten tietojen oikeutta" in {
          addQuery(query, MockUsers.viranomainen) {
            verifyResponseStatus(403, KoskiErrorCategory.forbidden())
          }
        }

        "Kyselyä ei voi käyttää muuna palvelukäyttäjänä" in {
          addQuery(query, MockUsers.omniaPalvelukäyttäjä) {
            verifyResponseStatus(403, KoskiErrorCategory.forbidden())
          }
        }

        "Kyselystä jää audit log -merkinnät" in {
          AuditLogTester.clearMessages()
          val queryId = addQuerySuccessfully(getQuery(oppijaOids), user) { response =>
            response.status should equal(QueryState.pending)
            response.queryId
          }
          val complete = waitForCompletion(queryId, user)

          verifyResultAndContent(complete.files.last, user) {
            val json = JsonMethods.parse(body)
            val oos = json.asInstanceOf[JArray]
            oos.arr.map { v =>
              val oppijaOid = (v \ "oppijaOid").extract[String]
              val ooOidit = (v \ "opiskeluoikeudet").extract[List[JObject]].map(oo => (oo \ "oid").extract[String])
              val virheellisetOidit = (v \ "virheellisetOpiskeluoikeudet").extractOpt[List[JObject]].getOrElse(Nil).map(oo => (oo \ "oid").extract[String])
              (oppijaOid, (ooOidit ++ virheellisetOidit).mkString(","))
            }.last match {
              case (oppijaOid, opiskeluoikeusOidit) => AuditLogTester.verifyLastAuditLogMessageForOperation(Map(
                "operation" -> "SUORITUSPALVELU_OPISKELUOIKEUS_HAKU",
                "target" -> Map(
                  "oppijaHenkiloOid" -> oppijaOid,
                  "opiskeluoikeusOid" -> opiskeluoikeusOidit,
                  "massaluovutusId" -> queryId,
                  "massaluovutusTiedosto" -> complete.files.last.split("/").last,
                ),
              ))
            }
          }
        }
      }

      "Palautuneen datan filtteröinti" - {

        def getOpiskeluoikeudet(tyyppi: Option[String] = None): List[JValue] = {
          val query = getQuery(oppijaOids)
          val queryId = addQuerySuccessfully(query, user) { response =>
            response.status should equal(QueryState.pending)
            response.queryId
          }
          val complete = waitForCompletion(queryId, user)

          val jsonFiles = complete.files.map { file =>
            verifyResultAndContent(file, user) {
              JsonMethods.parse(body)
            }
          }

          val oos = jsonFiles.flatMap {
            case JArray(a) => a
            case _ => Nil
          }.map(_ \ "opiskeluoikeudet").flatMap {
            case JArray(a) => a
            case _ => Nil
          }
          tyyppi match {
            case Some(t) => oos.filter(oo => (oo \ "tyyppi" \ "koodiarvo").extractOpt[String].contains(t))
            case None => oos
          }
        }

        def getSuoritukset(ooTyyppi: Option[String] = None): List[JValue] =
          getOpiskeluoikeudet(ooTyyppi)
            .map(_ \ "suoritukset")
            .collect { case JArray(list) => list }
            .flatten

        def extractStrings(values: List[JValue], path: JValue => JValue): List[String] =
          values
            .flatMap(path(_).extractOpt[String])
            .distinct
            .sorted

        def tyyppi(v: JValue) = v \ "tyyppi" \ "koodiarvo"

        def suorituksenTunniste(v: JValue) = v \ "koulutusmoduuli" \ "tunniste" \ "koodiarvo"

        def osasuoritustenMäärä(v: JValue) = v \ "osasuoritukset" match {
          case JArray(list) => Some(list.size)
          case _ => None
        }

        def viimeisinTila(v: JValue) = v \ "tila" \ "opiskeluoikeusjaksot" \ "tila" \ "koodiarvo" match {
          case JArray(list) => list.last
          case _ => JNothing
        }

        "Sisältää kaikkia tuettuja suoritustyyppejä" in {
          extractStrings(
            getSuoritukset(),
            tyyppi
          ) should equal(List(
            "aikuistenperusopetuksenoppimaara",
            "ammatillinentutkinto",
            "ammatillinentutkintoosittainen",
            "diatutkintovaihe",
            "ebtutkinto",
            "europeanschoolofhelsinkivuosiluokkasecondaryupper",
            "ibtutkinto",
            "internationalschooldiplomavuosiluokka",
            "lukionaineopinnot",
            "lukionoppiaineenoppimaara",
            "lukionoppimaara",
            "nuortenperusopetuksenoppiaineenoppimaara",
            "perusopetukseenvalmistavaopetus",
            "perusopetuksenoppiaineenoppimaara",
            "perusopetuksenoppimaara",
            "perusopetuksenvuosiluokka",
            "telma",
            "tuvakoulutuksensuoritus",
            "vstoppivelvollisillesuunnattukoulutus",
            "vstvapaatavoitteinenkoulutus"
          ))
        }

        "Sisältää mitätöityjä opiskeluoikeuksia" in {
          extractStrings(
            getOpiskeluoikeudet(),
            viimeisinTila
          ) should contain("mitatoity")
        }

        "Sisältää poistettuja opiskeluoikeuksia" in {
          val poistetutOpiskeluoikeudet = getOpiskeluoikeudet()
            .filter(v => (v \ "poistettu").extractOpt[Boolean].contains(true))

          poistetutOpiskeluoikeudet should not be empty

          poistetutOpiskeluoikeudet.foreach { oo =>
            (oo \ "oppijaOid") should not equal JNothing
            (oo \ "oid") should not equal JNothing
            (oo \ "versionumero") should not equal JNothing
            (oo \ "aikaleima") should not equal JNothing
          }
        }

        "Nuorten perusopetuksesta palautetaan perusopetuksen päättötodistus sekä 7., 8. ja 9. vuosiluokan suoritukset" in {
          extractStrings(
            getSuoritukset(Some("perusopetus")).filterNot(s => tyyppi(s).extract[String] == "nuortenperusopetuksenoppiaineenoppimaara"),
            suorituksenTunniste
          ) should equal(List(
            "201101", // Oppimäärän suoritus
            "7",  // Vuosiluokkien suoritukset
            "8",
            "9",
          ))
        }

        "Perusopetuksen suorituksille palautetaan oikea määrä osasuorituksia" in {
          val tunnisteetJaOsasuoritustenMäärät = getSuoritukset(Some("perusopetus"))
            .filterNot(s => tyyppi(s).extract[String] == "nuortenperusopetuksenoppiaineenoppimaara")
            .map(suoritus => suorituksenTunniste(suoritus).extract[String] -> osasuoritustenMäärä(suoritus))
            .sortBy(_._2.nonEmpty)
            .toMap

          tunnisteetJaOsasuoritustenMäärät("7") shouldBe None // 7. vuosiluokan suoritus
          tunnisteetJaOsasuoritustenMäärät("8") shouldBe None // 8. vuosiluokan suoritus
          tunnisteetJaOsasuoritustenMäärät("9") shouldBe None // 9. vuosiluokan suoritus, voi myös sisältää osasuorituksia
          tunnisteetJaOsasuoritustenMäärät("201101") shouldBe Some(23) // Oppimäärän suoritus
        }

        "Tutkintokoulutukseen valmentavan koulutuksen suorituksille palautetaan osasuoritukset ja niiden mahdolliset osasuoritukset" in {
          val tuvaSuoritukset = getSuoritukset(Some("tuva"))
          tuvaSuoritukset should not be empty

          // Päätason suorituksilla on osasuorituksia
          tuvaSuoritukset.foreach { suoritus =>
            osasuoritustenMäärä(suoritus) should not be None
          }

          // Valinnaisia osasuorituksia on olemassa
          val valinnaisetOsasuoritukset = tuvaSuoritukset
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))
            .filter(os => (os \ "koulutusmoduuli" \ "tunniste" \ "koodiarvo").extractOpt[String].contains("104"))
          valinnaisetOsasuoritukset.nonEmpty shouldBe true

          // Valinnaisilla osasuorituksilla on olemassa aliosasuorituksia
          valinnaisetOsasuoritukset.foreach(os =>
            osasuoritustenMäärä(os) should not be None
          )

          // Muun osan suorituksia on olemassa
          val muutOsasuoritukset = tuvaSuoritukset
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))
            .filter(os => !(os \ "koulutusmoduuli" \ "tunniste" \ "koodiarvo").extractOpt[String].contains("104"))
          muutOsasuoritukset.nonEmpty shouldBe true
        }

        "Ammatillisesta koulutuksesta palautetaan vain kokonainen ammatillinen tutkinto, osittainen ammatillinen tutkinto ja telma" in {
          extractStrings(
            getSuoritukset(Some("ammatillinenkoulutus")),
            tyyppi
          ) should equal(List(
            "ammatillinentutkinto",
            "ammatillinentutkintoosittainen",
            "telma"
          ))
        }

        "DIA-tutkinnon suoritukset palautetaan" in {
          extractStrings(
            getOpiskeluoikeudet(Some("diatutkinto")),
            viimeisinTila
          ) should equal(List(
            "lasna",
            "valmistunut"
          ))
        }

        "DIA-tutkinnoista palautetaan osasuoritukset ja alaosasuoritukset" in {
          val alaosasuoritukset = getSuoritukset(Some("diatutkinto"))
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))

          extractStrings(
            alaosasuoritukset,
            suorituksenTunniste
          ) should equal(List(
            "3",
            "4",
            "5",
            "6",
            "kirjallinenkoe",
          ))
        }

        "EB-tutkinnon suoritus palautetaan" in {
          extractStrings(
            getOpiskeluoikeudet(Some("ebtutkinto")),
            viimeisinTila
          ) should equal(List(
            "valmistunut"
          ))
        }

        "EB-tutkinnoista palautetaan osasuoritukset ja alaosasuoritukset" in {
          val alaosasuoritukset = getSuoritukset(Some("ebtutkinto"))
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))
            .flatMap(s => (s \ "osasuoritukset").extractOpt[List[JObject]].getOrElse(Nil))

          extractStrings(
            alaosasuoritukset,
            suorituksenTunniste
          ) should equal(List(
            "Final",
            "Oral",
            "Written"
          ))
        }

        "IB-tutkinnon suoritukset palautetaan" in {
          extractStrings(
            getOpiskeluoikeudet(Some("ibtutkinto")),
            viimeisinTila
          ) should equal(List(
            "lasna",
            "valmistunut"
          ))
        }

        "International School -opiskeluoikeuden suoritukset palautetaan" in {
          extractStrings(
            getOpiskeluoikeudet(Some("internationalschool")),
            viimeisinTila
          ) should equal(List(
            "lasna",
            "valmistunut"
          ))
        }

        "Opiskeluoikeudet sisältävät versionumeron ja aikaleiman sekä opiskeluoikeuden alkamis- ja päättymispäivän" in {
          val oos = getOpiskeluoikeudet()
            .filterNot(v => (v \ "poistettu").extractOpt[Boolean].contains(true))
          oos should not be empty
          oos.foreach { oo =>
            (oo \ "versionumero") should not equal JNothing
            (oo \ "aikaleima") should not equal JNothing
            (oo \ "alkamispäivä") should not equal JNothing
          }
          oos.exists { oo =>
            (oo \ "päättymispäivä") != JNothing
          } shouldBe true
        }
      }

      "Haku slave oidilla palauttaa master-oppijan" in {
        val query = getQuery(Seq(KoskiSpecificMockOppijat.slave.henkilö.oid))
        val queryId = addQuerySuccessfully(query, user) { response =>
          response.status should equal(QueryState.pending)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        val jsonFiles = complete.files.map { file =>
          verifyResultAndContent(file, user) {
            JsonMethods.parse(body)
          }
        }

        (jsonFiles.head.extract[Seq[JObject]].head \ "oppijaOid").extract[String] should equal(KoskiSpecificMockOppijat.master.oid)
      }

      "Haku master oidilla palauttaa oppijan slave-oidineen" in {
        val query = getQuery(Seq(KoskiSpecificMockOppijat.master.oid))
        val queryId = addQuerySuccessfully(query, user) { response =>
          response.status should equal(QueryState.pending)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        val jsonFiles = complete.files.map { file =>
          verifyResultAndContent(file, user) {
            JsonMethods.parse(body)
          }
        }

        (jsonFiles.head.extract[Seq[JObject]].head \ "kaikkiOidit").extract[Set[String]] should equal(Set(KoskiSpecificMockOppijat.master.oid, KoskiSpecificMockOppijat.slave.henkilö.oid))
      }

      "Haku master- ja slave oidilla samaan aikaan palauttaa vain yhden oppijan" in {
        val query = getQuery(Seq(KoskiSpecificMockOppijat.master.oid, KoskiSpecificMockOppijat.slave.henkilö.oid))
        val queryId = addQuerySuccessfully(query, user) { response =>
          response.status should equal(QueryState.pending)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        val jsonFiles = complete.files.map { file =>
          verifyResultAndContent(file, user) {
            JsonMethods.parse(body)
          }
        }

        jsonFiles.head.extract[Seq[JObject]].length should equal(1)
      }

      "Palautetulla opiskeluoikeudella on sen oppijan oid, jolle opiskeluoikeus on tallennettu" in {
        poistaOppijanOpiskeluoikeusDatat(KoskiSpecificMockOppijat.slave.henkilö)
        createOrUpdate(KoskiSpecificMockOppijat.slave.henkilö, defaultOpiskeluoikeus)

        val query = getQuery(Seq(KoskiSpecificMockOppijat.master.oid))
        val queryId = addQuerySuccessfully(query, user) { response =>
          response.status should equal(QueryState.pending)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        val jsonFiles = complete.files.map { file =>
          verifyResultAndContent(file, user) {
            JsonMethods.parse(body)
          }
        }

        val oppijatJaOpiskeluoikeudenTyypit = (jsonFiles.head.extract[Seq[JObject]].head \ "opiskeluoikeudet")
          .extract[Seq[JObject]]
          .map(oo => (oo \ "oppijaOid").extract[String] -> (oo \ "tyyppi" \ "koodiarvo").extract[String])

        oppijatJaOpiskeluoikeudenTyypit should contain(
          KoskiSpecificMockOppijat.slave.henkilö.oid -> OpiskeluoikeudenTyyppi.ammatillinenkoulutus.koodiarvo
        )
        oppijatJaOpiskeluoikeudenTyypit should contain(
          KoskiSpecificMockOppijat.master.oid -> OpiskeluoikeudenTyyppi.perusopetus.koodiarvo
        )
      }

      "Ei palauta tyhjää listaa oppijoista" in {
        poistaOppijanOpiskeluoikeusDatat(KoskiSpecificMockOppijat.tero)
        createOrUpdate(KoskiSpecificMockOppijat.tero, ExamplesPerusopetus.kuudennenLuokanOsaAikainenErityisopetusOpiskeluoikeus)

        val query = getQuery(Seq(KoskiSpecificMockOppijat.tero.oid))
        val queryId = addQuerySuccessfully(query, user) { response =>
          response.status should equal(QueryState.pending)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)
        complete.files shouldBe empty
      }

      "Palauttaa opiskeluoikeuden jolla on virheellisesti muodostettuja jaksoja ja rikkinäisiä koodiviitteitä ilman virhettä" in {
        val queryId = addQuerySuccessfully(getQuery(Seq(KoskiSpecificMockOppijat.kelaRikkinäinenOpiskeluoikeus.oid)), user) { response =>
          response.status should equal(QueryState.pending)
          response.queryId
        }

        val complete = waitForCompletion(queryId, user)

        val jsonFiles = complete.files.map { file =>
          verifyResultAndContent(file, user) {
            JsonMethods.parse(body)
          }
        }

        val oppijat = jsonFiles.head.extract[Seq[JObject]]
        oppijat.length shouldBe 1

        val virheelliset = oppijat.filter(oppija => (oppija \ "virheellisetOpiskeluoikeudet").extract[Seq[JObject]].nonEmpty)
        virheelliset shouldBe empty

        val opiskeluoikeudet = (oppijat.head \ "opiskeluoikeudet").extract[Seq[JObject]]
        val suoritustapa = (opiskeluoikeudet.head \ "suoritukset")(0) \ "suoritustapa" \ "koodiarvo"
        suoritustapa.extract[String] shouldBe "rikkinäinenKoodi"
      }
    }
  }


  "Luokalle jäämiset" - {
    "JSON" - {
      "Ei onnistu väärän organisaation tietoihin" in {
        addQuery(MassaluovutusQueryLuokalleJaaneetJson(organisaatioOid = Some(MockOrganisaatiot.jyväskylänNormaalikoulu)), MockUsers.helsinkiKatselija) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Ei onnistu, jos organisaatiota ei ole annettu, eikä sitä voida päätellä yksiselitteisesti" in {
        addQuery(MassaluovutusQueryLuokalleJaaneetJson(organisaatioOid = None), MockUsers.kahdenOrganisaatioPalvelukäyttäjä) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.massaluovutus.eiYksiselitteinenOrganisaatio())
        }
      }

      "Ei onnistu ilman oikeuksia sensitiivisen datan lukemiseen" in {
        addQuery(MassaluovutusQueryLuokalleJaaneetJson(organisaatioOid = Some(MockOrganisaatiot.jyväskylänNormaalikoulu)), MockUsers.tallentajaEiLuottamuksellinen) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Ei onnistu OPH:n katselijalle ilman luottamuksellisten tietojen oikeutta" in {
        addQuery(MassaluovutusQueryLuokalleJaaneetJson(organisaatioOid = Some(MockOrganisaatiot.jyväskylänNormaalikoulu)), MockUsers.viranomainen) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Luottamuksellisten tietojen oikeus muussa organisaatiossa ei riitä" in {
        addQuery(MassaluovutusQueryLuokalleJaaneetJson(organisaatioOid = Some(MockOrganisaatiot.helsinginKaupunki)), MockUsers.helsinkiIlmanLuottamuksellisiaTietoja) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Perusopetuksen lukuoikeus toisessa organisaatiossa ei riitä" in {
        val user = MockUsers.helsinkiEsiopetusTallentajaJaNormaalikoulunKatselija
        addQuery(MassaluovutusQueryLuokalleJaaneetJson(organisaatioOid = Some(MockOrganisaatiot.helsinginKaupunki)), user) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
        addQuery(MassaluovutusQueryLuokalleJaaneetJson(organisaatioOid = Some(MockOrganisaatiot.jyväskylänNormaalikoulu)), user) {
          verifyResponseStatusOk()
        }
      }

      "Kysely onnistuu ja palauttaa oikeat tiedostot" in {
        AuditLogTester.clearMessages()
        val user = MockUsers.helsinkiKatselija
        val queryId = addQuerySuccessfully(MassaluovutusQueryLuokalleJaaneetJson(organisaatioOid = None), user) { response =>
          response.status should equal(QueryState.pending)
          response.query.asInstanceOf[MassaluovutusQueryLuokalleJaaneet].organisaatioOid should contain(MockOrganisaatiot.helsinginKaupunki)
          response.queryId
        }
        val complete = waitForCompletion(queryId, user)

        complete.files should have length 2
        complete.files.foreach(verifyResult(_, user))

        // Jokaisesta tulostiedostosta yksi merkintä, joka yhdistyy latauksen merkintään kyselyn tunnisteella ja tiedostonimellä
        val merkinnät = AuditLogTester.getLogMessages
          .map(JsonMethods.parse(_))
          .filter(m => (m \ "operation").extractOpt[String].contains("OPISKELUOIKEUS_KATSOMINEN"))
          .map(m => ((m \ "target" \ "massaluovutusId").extract[String], (m \ "target" \ "massaluovutusTiedosto").extract[String], (m \ "target" \ "oppijaHenkiloOid").extract[String]))
        merkinnät.map(m => (m._1, m._2)) should contain theSameElementsAs complete.files.map(f => (queryId, f.split("/").last))
        merkinnät.map(_._3) should contain(KoskiSpecificMockOppijat.perusopetuksenTiedonsiirto.oid)
      }

      "Toisen käyttäjän kyselyn tietoja ei voi hakea" in {
        val queryId = addQuerySuccessfully(MassaluovutusQueryLuokalleJaaneetJson(organisaatioOid = None), MockUsers.helsinkiKatselija)(_.queryId)
        getQuery(queryId, MockUsers.jyväskylänKatselijaEsiopetus) {
          verifyResponseStatus(404, KoskiErrorCategory.notFound())
        }
      }
    }
  }
}
