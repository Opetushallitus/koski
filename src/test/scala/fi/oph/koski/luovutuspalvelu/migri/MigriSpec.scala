package fi.oph.koski.luovutuspalvelu.migri

import fi.oph.koski.api.misc.OpiskeluoikeusTestMethodsAmmatillinen
import fi.oph.koski.luovutuspalvelu.HetuRequest
import fi.oph.koski.{DirtiesFixtures, KoskiApplicationForTests, KoskiHttpSpec}
import fi.oph.koski.documentation.AmmatillinenExampleData.arviointiKiitettävä
import fi.oph.koski.documentation.{AmmatillinenOldExamples, ExamplesLukio2019, MuunAmmatillisenKoulutuksenExample}
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat._
import fi.oph.koski.http.{ErrorMatcher, HttpStatus, KoskiErrorCategory}
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.koskiuser.{AuthenticationUser, KoskiSpecificSession, KäyttöoikeusViranomainen, MockUser, MockUsers, Palvelurooli, Rooli}
import fi.oph.koski.log.AuditLogTester
import fi.oph.koski.schema._
import fi.oph.koski.util.WithWarnings
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

import java.net.InetAddress
import java.time.LocalDate

class MigriSpec extends AnyFreeSpec with KoskiHttpSpec with OpiskeluoikeusTestMethodsAmmatillinen with Matchers with DirtiesFixtures {

  val user = MockUsers.migriKäyttäjä

  private val migriCertificateHeaders: Headers = Map(
    "x-amzn-mtls-clientcert-subject" -> "CN=migri",
    "x-amzn-mtls-clientcert-serial-number" -> "123",
    "x-amzn-mtls-clientcert-issuer" -> "CN=mock-issuer",
    "X-Forwarded-For" -> "0.0.0.0"
  )

  "Oppijaa ei löydy, palautetaan 404" in {
    postOid(eiKoskessa.oid, user) {
      verifyResponseStatus(404, ErrorMatcher.regex(KoskiErrorCategory.notFound.oppijaaEiLöydyTaiEiOikeuksia, ".*".r))
    }
  }

  "Oppijalla ei ole migriä kiinnostavia opiskeluoikeuksia, palautetaan 404" in {
    postOid(luva.oid, user) {
      verifyResponseStatus(404, ErrorMatcher.regex(KoskiErrorCategory.notFound.oppijaaEiLöydyTaiEiOikeuksia, ".*".r))
    }
  }

  "Oppijan opiskeluoikeus ei sisällä migriä kiinnostavia päätason suorituksia, palautetaan 404" in {
    postOid(muuAmmatillinen.oid, user) {
      verifyResponseStatus(404, ErrorMatcher.regex(KoskiErrorCategory.notFound.oppijaaEiLöydyTaiEiOikeuksia, ".*".r))
    }
  }

  "Jos taustajärjestelmästä (virta/ytr) ei saa haettua opiskeluoikeuksia, se kerrotaan virheviestissä" in {
    postOid(virtaEiVastaa.oid, user) {
      verifyResponseStatus(503, KoskiErrorCategory.unavailable.virta())
    }
  }

  "Ammatillinen opiskeluoikeus voidaan hakea" in {
    postOid(ammattilainen.oid, user) {
      verifyResponseStatusOk()
    }
  }

  "Korkeakoulun opiskeluoikeus voidaan hakea ja maksettavat lukuvuosimaksut palautetaan" in {
    postHetu(Some("250668-293Y"), user) {
      verifyResponseStatusOk()
      val oppija = JsonSerializer.parse[MigriOppija](body)
      val maksettavatLukuvuosimaksut = oppija.opiskeluoikeudet.flatMap(_.lisätiedot).flatMap(_.maksettavatLukuvuosimaksut).flatten

      maksettavatLukuvuosimaksut shouldBe List(KorkeakoulunOpiskeluoikeudenLukuvuosimaksu(
        alku = LocalDate.of(2015, 10, 20),
        loppu = Some(LocalDate.of(2016, 4, 12)),
        summa = Some(4000)
      ))
    }
  }

  "Ammatillisen opiskeluoikeuden jaksoilta palautetaan opintojen rahoitus" in {
    verifyResponseContent(ammattilainen.oid, user) { migriOppija =>
      val jaksot = migriOppija.opiskeluoikeudet.flatMap(_.tila.opiskeluoikeusjaksot)

      jaksot should have length 2
      jaksot.map(_.opintojenRahoitus.map(_.koodiarvo)) shouldBe List(Some("4"), Some("4"))
    }
  }

  "Muiden kuin ammatillisten opiskeluoikeuksien jaksoilta ei palauteta opintojen rahoitusta" in {
    verifyResponseContent(uusiLukio.oid, user) { migriOppija =>
      val jaksot = migriOppija.opiskeluoikeudet.flatMap(_.tila.opiskeluoikeusjaksot)

      jaksot should not be empty
      jaksot.flatMap(_.opintojenRahoitus) shouldBe empty
    }
  }

  "Korkeakoulun opiskeluoikeuden lisätiedoista palautetaan rahoituslähdejaksot" in {
    verifyResponseContent(amkKesken.oid, user) { migriOppija =>
      val rahoituslähdeJaksot = migriOppija.opiskeluoikeudet.flatMap(_.lisätiedot).flatMap(_.rahoituslähdeJaksot).flatten

      rahoituslähdeJaksot.map(j => (j.alku, j.loppu, j.rahoituslähde.koodiarvo)) shouldBe List(
        (LocalDate.of(2011, 8, 25), Some(LocalDate.of(2011, 7, 31)), "1"),
        (LocalDate.of(2014, 8, 25), Some(LocalDate.of(2019, 7, 31)), "1")
      )
    }
  }

  "Oppijan opiskeluoikeuksista ja suorituksista palautetaan vain migriä kiinnostavat" in {
    resetFixtures()
    putOpiskeluoikeus(MuunAmmatillisenKoulutuksenExample.muuAmmatillinenKoulutusOpiskeluoikeus, ammattilainen) {
      verifyResponseStatusOk()
    }
    verifyResponseContent(ammattilainen.oid, user) { migriOppija =>
      val opiskeluoikeusTyypit = migriOppija.opiskeluoikeudet.map(_.tyyppi.koodiarvo)
      val suoritusTyypit = migriOppija.opiskeluoikeudet.flatMap(_.suoritukset.map(_.tyyppi.koodiarvo))

      opiskeluoikeusTyypit should contain theSameElementsAs(List("ammatillinenkoulutus"))
      suoritusTyypit should contain theSameElementsAs(List("ammatillinentutkinto"))
    }
  }

  "Master-slave haut" - {
    val masterOppija = KoskiSpecificMockOppijat.oppivelvollisuustietoMaster
    val slaveOppija1 = KoskiSpecificMockOppijat.oppivelvollisuustietoSlave1
    val slaveOppija2 = KoskiSpecificMockOppijat.oppivelvollisuustietoSlave2

    "Master-oppijalle tallennettu opiskeluoikeus löytyy slave-oppijan oidilla" in {
      resetFixtures()

      val uusiOo = ExamplesLukio2019.opiskeluoikeus.copy().withLisääPuuttuvaMaksuttomuustieto
      putOpiskeluoikeus(uusiOo, masterOppija, authHeaders(MockUsers.jyväskyläTallentaja) ++ jsonContent) {
        verifyResponseStatusOk()
      }

      postOid(slaveOppija1.henkilö.oid, user) {
        verifyResponseStatusOk()

        val oppija = JsonSerializer.parse[MigriOppija](body)

        oppija should not be (null)
      }
    }


    "Slave-oppijalle tallennettu opiskeluoikeus löytyy slave-oppijan oidilla" in {
      resetFixtures()

      val uusiOo = ExamplesLukio2019.opiskeluoikeus.copy().withLisääPuuttuvaMaksuttomuustieto
      putOpiskeluoikeus(uusiOo, slaveOppija1.henkilö, authHeaders(MockUsers.jyväskyläTallentaja) ++ jsonContent) {
        verifyResponseStatusOk()
      }

      postOid(slaveOppija1.henkilö.oid, user) {
        verifyResponseStatusOk()

        val oppija = JsonSerializer.parse[MigriOppija](body)

        oppija should not be (null)
      }
    }

    "Slave-oppijalle tallennettu opiskeluoikeus löytyy master-oppijan oidilla" in {
      resetFixtures()

      val uusiOo = ExamplesLukio2019.opiskeluoikeus.copy().withLisääPuuttuvaMaksuttomuustieto
      putOpiskeluoikeus(uusiOo, slaveOppija1.henkilö, authHeaders(MockUsers.jyväskyläTallentaja) ++ jsonContent) {
        verifyResponseStatusOk()
      }

      postOid(masterOppija.oid, user) {
        verifyResponseStatusOk()

        val oppija = JsonSerializer.parse[MigriOppija](body)

        oppija should not be (null)
      }
    }

    "Slave-oppijalle tallennettu opiskeluoikeus löytyy sisarus-slaven oidilla" in {
      resetFixtures()

      val uusiOo = ExamplesLukio2019.opiskeluoikeus.copy().withLisääPuuttuvaMaksuttomuustieto
      putOpiskeluoikeus(uusiOo, slaveOppija1.henkilö, authHeaders(MockUsers.jyväskyläTallentaja) ++ jsonContent) {
        verifyResponseStatusOk()
      }

      postOid(slaveOppija2.henkilö.oid, user) {
        verifyResponseStatusOk()

        val oppija = JsonSerializer.parse[MigriOppija](body)

        oppija should not be (null)
      }
    }
  }

  "Oidilla hakeminen luo auditlogin" in {
    AuditLogTester.clearMessages()
    postOid(ammattilainen.oid, user) {
      verifyResponseStatusOk()
      AuditLogTester.verifyLastAuditLogMessageForOperation(Map("operation" -> "OPISKELUOIKEUS_KATSOMINEN"))
    }
  }

  "Hetulla hakeminen luo auditlogin" in {
    AuditLogTester.clearMessages()
    postHetu(ammattilainen.hetu, user) {
      verifyResponseStatusOk()
      AuditLogTester.verifyLastAuditLogMessageForOperation(Map("operation" -> "OPISKELUOIKEUS_KATSOMINEN"))
    }
  }

  "YKI-tiedot" - {
    val ykiOppija = KoskiSpecificMockOppijat.kielitutkinnonSuorittaja

    "palautetaan oidilla, kun ykitiedot=true, ja opiskeluoikeudet-lista on tyhjä" in {
      postOid(ykiOppija.oid, user, ykitiedot = true) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[MigriOppija](body)

        oppija.henkilö.oid shouldBe ykiOppija.oid
        oppija.opiskeluoikeudet shouldBe Nil

        val ykitiedot = oppija.ykitiedot.getOrElse(fail("ykitiedot puuttuu vastauksesta"))
        ykitiedot should have length 2
        ykitiedot.flatMap(_.suoritukset).map(_.tyyppi.koodiarvo).distinct shouldBe List("yleinenkielitutkinto")
        ykitiedot.flatMap(_.suoritukset).map(_.koulutusmoduuli.kieli.koodiarvo) should contain theSameElementsAs List("FI", "SV")
        ykitiedot.flatMap(_.suoritukset).flatMap(_.osasuoritukset).flatten.flatMap(_.arviointi).flatten should not be empty
        body should not include "lähdejärjestelmänId"
      }
    }

    "palautetaan hetulla, kun ykitiedot=true" in {
      postHetu(ykiOppija.hetu, user, ykitiedot = true) {
        verifyResponseStatusOk()
        val oppija = JsonSerializer.parse[MigriOppija](body)
        oppija.opiskeluoikeudet shouldBe Nil
        oppija.ykitiedot.map(_.length) shouldBe Some(2)
      }
    }

    "ykitiedot-kenttää ei palauteta ilman parametria" in {
      postOid(ammattilainen.oid, user) {
        verifyResponseStatusOk()
        body should not include "\"ykitiedot\""
        JsonSerializer.parse[MigriOppija](body).ykitiedot shouldBe None
      }
    }

    "kielitutkinnon suorittajalle palautetaan 404 ilman parametria" in {
      postOid(ykiOppija.oid, user) {
        verifyResponseStatus(404, ErrorMatcher.regex(KoskiErrorCategory.notFound.oppijaaEiLöydyTaiEiOikeuksia, ".*".r))
      }
    }

    "oppijalle ilman YKI-suorituksia palautetaan 404, vaikka ykitiedot=true" in {
      postOid(ammattilainen.oid, user, ykitiedot = true) {
        verifyResponseStatus(404, ErrorMatcher.regex(KoskiErrorCategory.notFound.oppijaaEiLöydyTaiEiOikeuksia, ".*".r))
      }
    }

    "tuntemattomalle oppijalle palautetaan 404, kun ykitiedot=true" in {
      postOid(eiKoskessa.oid, user, ykitiedot = true) {
        verifyResponseStatus(404, ErrorMatcher.regex(KoskiErrorCategory.notFound.oppijaaEiLöydyTaiEiOikeuksia, ".*".r))
      }
    }

    "YKI-haku luo auditlogin kutsujan nimissä" in {
      AuditLogTester.clearMessages()
      postOid(ykiOppija.oid, user, ykitiedot = true) {
        verifyResponseStatusOk()
        AuditLogTester.verifyLastAuditLogMessageForOperation(Map(
          "operation" -> "OPISKELUOIKEUS_KATSOMINEN",
          "user" -> Map("oid" -> user.oid),
          "target" -> Map("oppijaHenkiloOid" -> ykiOppija.oid)
        ))
      }
    }

    "tuotannossa parametri jätetään huomiotta" - {
      val tuotannonService = new MigriOppijaService(KoskiApplicationForTests) {
        override protected def ykitiedotKäytössä: Boolean = false
      }
      val session = user.toKoskiSpecificSession(KoskiApplicationForTests.käyttöoikeusRepository)

      "kielitutkinnon suorittajalle palautetaan 404" in {
        tuotannonService.findByOid(ykiOppija.oid, ykitiedot = true)(session).left.map(_.statusCode) shouldBe Left(404)
      }

      "Koski-tiedot palautetaan ilman ykitiedot-kenttää" in {
        val oppija = tuotannonService.findByOid(ammattilainen.oid, ykitiedot = true)(session)
        oppija.map(_.ykitiedot) shouldBe Right(None)
        oppija.map(_.opiskeluoikeudet.map(_.tyyppi.koodiarvo)) shouldBe Right(List("ammatillinenkoulutus"))
      }
    }
  }

  "Lisätiedot-rakenne palautetaan, jos osasuorituksen lisätietojen tunnisteen koodiarvo on 'mukautettu'" in {
    resetFixtures()
    val lisätiedot = Some(List(AmmatillisenTutkinnonOsanLisätieto(
      Koodistokoodiviite("mukautettu", "ammatillisentutkinnonosanlisatieto"),
      LocalizedString.finnish("lisätiedot")
    )))
    val opiskeluoikeus = modifyOsasuoritukset(
      AmmatillinenOldExamples.mukautettu.opiskeluoikeudet.head,
      lisätiedot,
      None
    )
    putOpiskeluoikeus(opiskeluoikeus, luva) {
      verifyResponseStatusOk()
    }
    verifyResponseContent(luva.oid, user) { migriOppija =>
      val lisätiedot = migriOppija.opiskeluoikeudet.flatMap(lisätiedotRakenteet)
      lisätiedot shouldBe List(AmmatillisenTutkinnonOsanLisätieto(
        Koodistokoodiviite("mukautettu", "ammatillisentutkinnonosanlisatieto"),
        LocalizedString.finnish("lisätiedot")
      ))
    }
  }

  "Lisätiedot-rakenne palautetaan aliosasuoritukselle, jos aliosasuorituksen lisätietojen tunnisteen koodiarvo on 'mukautettu'" in {
    resetFixtures()
    val lisätiedot = Some(List(AmmatillisenTutkinnonOsanLisätieto(
      Koodistokoodiviite("mukautettu", "ammatillisentutkinnonosanlisatieto"),
      LocalizedString.finnish("lisätiedot")
    )))

    val osasuoritus = AmmatillinenOldExamples.mukautettuTutkinnonOsa.copy(
      lisätiedot = None,
      osasuoritukset = Some(List(
        YhteisenTutkinnonOsanOsaAlueenSuoritus(
          koulutusmoduuli = AmmatillisenTutkinnonÄidinkieli(
            Koodistokoodiviite("AI", "ammatillisenoppiaineet"),
            pakollinen = true,
            kieli = Koodistokoodiviite("AI1", "oppiaineaidinkielijakirjallisuus"),
            laajuus = Some(LaajuusOsaamispisteissä(11))
          ),
          arviointi = Some(List(arviointiKiitettävä)),
          lisätiedot = lisätiedot
        )
      ))
    )
    val suoritukset = AmmatillinenOldExamples.mukautettu.opiskeluoikeudet.head.suoritukset
    val opiskeluoikeus = AmmatillinenOldExamples.mukautettu.opiskeluoikeudet.head.withSuoritukset(suoritukset.map(_.withOsasuoritukset(Some(List(osasuoritus)))))

    putOpiskeluoikeus(opiskeluoikeus, luva) {
      verifyResponseStatusOk()
    }
    verifyResponseContent(luva.oid, user) { migriOppija =>
      val lisätiedot = migriOppija.opiskeluoikeudet.flatMap(lisätiedotRakenteet)
      lisätiedot shouldBe List(AmmatillisenTutkinnonOsanLisätieto(
        Koodistokoodiviite("mukautettu", "ammatillisentutkinnonosanlisatieto"),
        LocalizedString.finnish("lisätiedot")
      ))
    }
  }

  "Muilla koodiarvoilla lisätiedot-rakenne on piilotettu" in {
    resetFixtures()
    val lisätiedot = Some(List(AmmatillisenTutkinnonOsanLisätieto(
      Koodistokoodiviite("muu", "ammatillisentutkinnonosanlisatieto"),
      LocalizedString.finnish("lisätiedot")
    )))
    val opiskeluoikeus = modifyOsasuoritukset(
      AmmatillinenOldExamples.mukautettu.opiskeluoikeudet.head,
      lisätiedot,
      None
    )
    putOpiskeluoikeus(opiskeluoikeus, luva) {
      verifyResponseStatusOk()
    }
    verifyResponseContent(luva.oid, user) { migriOppija =>
      val lisätiedot = migriOppija.opiskeluoikeudet.flatMap(lisätiedotRakenteet)
      lisätiedot shouldBe(Nil)
    }
  }

  "Muilla koodiarvoilla lisätiedot-rakenne on piilotettu myös aliosasuorituksilta" in {
    resetFixtures()
    val lisätiedot = Some(List(AmmatillisenTutkinnonOsanLisätieto(
      Koodistokoodiviite("muu", "ammatillisentutkinnonosanlisatieto"),
      LocalizedString.finnish("lisätiedot")
    )))

    val osasuoritus = AmmatillinenOldExamples.mukautettuTutkinnonOsa.copy(
      lisätiedot = None,
      osasuoritukset = Some(List(
        YhteisenTutkinnonOsanOsaAlueenSuoritus(
          koulutusmoduuli = AmmatillisenTutkinnonÄidinkieli(
            Koodistokoodiviite("AI", "ammatillisenoppiaineet"),
            pakollinen = true,
            kieli = Koodistokoodiviite("AI1", "oppiaineaidinkielijakirjallisuus"),
            laajuus = Some(LaajuusOsaamispisteissä(11))
          ),
          arviointi = Some(List(arviointiKiitettävä)),
          lisätiedot = lisätiedot
        )
      ))
    )
    val suoritukset = AmmatillinenOldExamples.mukautettu.opiskeluoikeudet.head.suoritukset
    val opiskeluoikeus = AmmatillinenOldExamples.mukautettu.opiskeluoikeudet.head.withSuoritukset(suoritukset.map(_.withOsasuoritukset(Some(List(osasuoritus)))))

    putOpiskeluoikeus(opiskeluoikeus, luva) {
      verifyResponseStatusOk()
    }
    verifyResponseContent(luva.oid, user) { migriOppija =>
      val lisätiedot = migriOppija.opiskeluoikeudet.flatMap(lisätiedotRakenteet)
      lisätiedot shouldBe(Nil)
    }
  }

  "Palauttaa ammatillisen tutkinnon osan/osien suorituksen useasta tutkinnosta" in {
    verifyResponseContent(osittainenAmmattitutkintoUseastaTutkinnostaKesken.oid, user) { migriOppija =>
      migriOppija.opiskeluoikeudet.length shouldBe 1
      migriOppija.opiskeluoikeudet.head.suoritukset.length shouldBe 1
      migriOppija.opiskeluoikeudet.head.lisätiedot.get.majoitus.get.length shouldBe 1

      val suoritus = migriOppija.opiskeluoikeudet.head.suoritukset.head
      suoritus.koulutusmoduuli.tunniste.koodiarvo shouldBe "ammatillinentutkintoosittainenuseastatutkinnosta"
      suoritus.koulutusmoduuli.tunniste.koodistoUri shouldBe Some("suorituksentyyppi")
      suoritus.tyyppi.koodiarvo shouldBe "ammatillinentutkintoosittainen"

      val tutkinnonOsat = suoritus.osasuoritukset.get
      tutkinnonOsat.length shouldBe 7
      tutkinnonOsat.flatMap(_.arviointi).flatten.foreach(a => {
        a.hyväksytty shouldBe true
        a.arviointiPäivä.isDefined shouldBe true
      })
      tutkinnonOsat.flatMap(_.tutkinto).length shouldBe 7

      val tutkinnonOsanOsaAlueet = tutkinnonOsat.flatMap(_.osasuoritukset).flatten
      tutkinnonOsanOsaAlueet.length shouldBe 15
      tutkinnonOsanOsaAlueet.flatMap(_.arviointi).flatten.foreach(a => {
        a.hyväksytty shouldBe true
        a.arviointiPäivä.isDefined shouldBe true
      })
    }
  }

  "Koski-haku järjestelmäsessiolla" - {
    "luo auditlogin kutsujan nimissä" in {
      AuditLogTester.clearMessages()
      postOid(ammattilainen.oid, user) {
        verifyResponseStatusOk()
        AuditLogTester.verifyLastAuditLogMessageForOperation(Map(
          "operation" -> "OPISKELUOIKEUS_KATSOMINEN",
          "user" -> Map("oid" -> user.oid),
          "target" -> Map("oppijaHenkiloOid" -> ammattilainen.oid)
        ))
      }
    }

    // Ennen järjestelmäsessiota haku tehtiin Migrin omalla sessiolla, jolloin sen tuotannon lukuoikeudet rajasivat tuloksen.
    "palauttaa saman kuin haku Migrin tuotannon lukuoikeuksilla" in {
      val migrinTuotantoroolit = new KoskiSpecificSession(
        AuthenticationUser(user.oid, user.username, user.username, None),
        "fi",
        InetAddress.getLoopbackAddress,
        "",
        Set(KäyttöoikeusViranomainen(
          List(Rooli.MIGRI, Rooli.GLOBAALI_LUKU_PERUSOPETUS, Rooli.GLOBAALI_LUKU_TOINEN_ASTE, Rooli.GLOBAALI_LUKU_KORKEAKOULU)
            .map(Palvelurooli("KOSKI", _))
        ))
      )
      val app = KoskiApplicationForTests

      def migrinOmillaOikeuksilla(oppija: => Either[HttpStatus, WithWarnings[Oppija]]): Either[HttpStatus, MigriOppija] =
        oppija
          .flatMap(_.warningsToLeft)
          .flatMap(o => ConvertMigriSchema.convert(o).toRight(KoskiErrorCategory.notFound.oppijaaEiLöydyTaiEiOikeuksia()))

      val vertailut = KoskiSpecificMockOppijat.defaultOppijat.map(_.henkilö).flatMap { henkilö =>
        val oidilla = (
          migrinOmillaOikeuksilla(app.oppijaFacade.findOppija(henkilö.oid, findMasterIfSlaveOid = true, useVirta = true, useYtr = true)(migrinTuotantoroolit)),
          app.migriOppijaService.findByOid(henkilö.oid, ykitiedot = false)(migrinTuotantoroolit)
        )
        val hetulla = henkilö.hetu.map(hetu => (
          migrinOmillaOikeuksilla(app.oppijaFacade.findOppijaByHetuOrCreateIfInYtrOrVirta(hetu, useVirta = true, useYtr = true)(migrinTuotantoroolit)),
          app.migriOppijaService.findByHetu(hetu, ykitiedot = false)(migrinTuotantoroolit)
        ))
        (henkilö.oid, oidilla) :: hetulla.map(henkilö.oid + " (hetu)" -> _).toList
      }

      vertailut.count { case (_, (vanha, _)) => vanha.isRight } should be > 50
      vertailut.filter { case (_, (vanha, uusi)) => vanha != uusi }.map(_._1) shouldBe empty
    }
  }

  private def postOid[A](oid: String, user: MockUser, ykitiedot: Boolean = false)(f: => A): A = {
    post(
      s"api/luovutuspalvelu/migri/oid?ykitiedot=$ykitiedot",
      JsonSerializer.writeWithRoot(MigriOidRequest(oid)),
      headers = migriCertificateHeaders ++ jsonContent
    )(f)
  }

  private def postHetu[A](hetu: Option[String], user: MockUser, ykitiedot: Boolean = false)(f: => A): A = {
    post(
      s"api/luovutuspalvelu/migri/hetu?ykitiedot=$ykitiedot",
      JsonSerializer.writeWithRoot(HetuRequest(hetu.get)),
      headers = migriCertificateHeaders ++ jsonContent
    )(f)
  }

  private def verifyResponseContent[A](oid: String, user: MockUser)(verify: MigriOppija => A): A = {
    postOid(oid, user) {
      verifyResponseStatusOk()
      val oppija = JsonSerializer.parse[MigriOppija](body)
      verify(oppija)
    }
  }

  private def lisätiedotRakenteet(opiskeluoikeus: MigriOpiskeluoikeus): Seq[AmmatillisenTutkinnonOsanLisätieto] = {
    val osasuoritukset = opiskeluoikeus.suoritukset.flatMap(_.osasuoritukset).flatten
    val osasuoritustenOsasuoritukset = osasuoritukset.flatMap(_.osasuoritukset).flatten
    (osasuoritukset.flatMap(_.lisätiedot) ++ osasuoritustenOsasuoritukset.flatMap(_.lisätiedot)).flatten
  }

  def modifyOsasuoritukset(
    opiskeluoikeus: Opiskeluoikeus,
    lisätiedot: Option[List[AmmatillisenTutkinnonOsanLisätieto]],
    tunnustettu: Option[OsaamisenTunnustaminen]
  ) = {
    import mojave._

    val lisätiedotTraversal = traversal[Opiskeluoikeus]
      .field[List[PäätasonSuoritus]]("suoritukset").items
      .field[Option[List[Suoritus]]]("osasuoritukset").items.items
      .ifInstanceOf[AmmatillisenTutkinnonOsanSuoritus]
      .field[Option[List[AmmatillisenTutkinnonOsanLisätieto]]]("lisätiedot")

    val tunnustettuTraversal = traversal[Opiskeluoikeus]
      .field[List[PäätasonSuoritus]]("suoritukset").items
      .field[Option[List[Suoritus]]]("osasuoritukset").items.items
      .ifInstanceOf[AmmatillisenTutkinnonOsanSuoritus]
      .field[Option[OsaamisenTunnustaminen]]("tunnustettu")

    val lisätiedoilla = lisätiedotTraversal.set(opiskeluoikeus)(lisätiedot)
    tunnustettuTraversal.set(lisätiedoilla)(tunnustettu)
  }
}
