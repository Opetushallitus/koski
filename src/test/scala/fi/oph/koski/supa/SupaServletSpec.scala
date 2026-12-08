package fi.oph.koski.supa

import fi.oph.koski.api.misc.{OpiskeluoikeusTestMethods, OpiskeluoikeusTestMethodsAmmatillinen}
import fi.oph.koski.db.PostgresDriverWithJsonSupport.api.actionBasedSQLInterpolation
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.koskiuser.{KoskiMockUser, MockUsers}
import fi.oph.koski.log.AuditLogTester
import fi.oph.koski.schema.{AmmatillinenOpiskeluoikeus, LukionOpiskeluoikeus}
import fi.oph.koski.{DatabaseTestMethods, KoskiHttpSpec}
import org.json4s.jackson.JsonMethods
import org.json4s.DefaultFormats
import org.scalatest.BeforeAndAfterEach
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.duration.DurationInt

class SupaServletSpec
  extends AnyFreeSpec
    with KoskiHttpSpec
    with OpiskeluoikeusTestMethods
    with OpiskeluoikeusTestMethodsAmmatillinen
    with DatabaseTestMethods
    with Matchers
    with BeforeAndAfterEach {

  implicit val formats: DefaultFormats.type = DefaultFormats

  override protected def beforeEach(): Unit = {
    super.beforeEach()
    AuditLogTester.clearMessages()
  }

  "GET /api/supa/:oid/:version" - {
    "Peruskäyttö" - {
      "Palauttaa opiskeluoikeuden tietyn version" in {
        val oppija = KoskiSpecificMockOppijat.amis
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(oppija)
        val oid = opiskeluoikeus.oid.get
        val versio = opiskeluoikeus.versionumero.get

        getSupaVersio(oid, versio, MockUsers.paakayttaja) {
          verifyResponseStatusOk()
          val json = JsonMethods.parse(body)
          (json \ "oppijaOid").extract[String] should equal(oppija.oid)
          (json \ "opiskeluoikeus" \ "oid").extract[String] should equal(oid)
          (json \ "opiskeluoikeus" \ "versionumero").extract[Int] should equal(versio)
          (json \ "kaikkiOidit").extract[List[String]] should contain(oppija.oid)
          (json \ "aikaleima").extract[String] should not be empty
        }
      }

      "Palauttaa myös aiemman version opiskeluoikeudesta" in {
        val oppija = KoskiSpecificMockOppijat.amis
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(oppija).asInstanceOf[AmmatillinenOpiskeluoikeus]
        val oid = opiskeluoikeus.oid.get

        // Luo uusi versio päivittämällä opiskeluoikeutta
        val päivitettyOo = opiskeluoikeus.copy(arvioituPäättymispäivä = Some(java.time.LocalDate.now().plusYears(1)))
        putOpiskeluoikeus(päivitettyOo, oppija) {
          verifyResponseStatusOk()
        }

        // Hae versio 1
        getSupaVersio(oid, 1, MockUsers.paakayttaja) {
          verifyResponseStatusOk()
          val json = JsonMethods.parse(body)
          (json \ "opiskeluoikeus" \ "versionumero").extract[Int] should equal(1)
        }

        // Hae versio 2
        getSupaVersio(oid, 2, MockUsers.paakayttaja) {
          verifyResponseStatusOk()
          val json = JsonMethods.parse(body)
          (json \ "opiskeluoikeus" \ "versionumero").extract[Int] should equal(2)
        }
      }

      "Palauttaa oppijan kaikki oidit (master ja slave)" in {
        val slaveOppija = KoskiSpecificMockOppijat.slave
        val masterOppija = KoskiSpecificMockOppijat.master

        val opiskeluoikeudet = getOpiskeluoikeudet(masterOppija.oid, MockUsers.paakayttaja)
        val opiskeluoikeus = opiskeluoikeudet.headOption.getOrElse(fail("Ei löytynyt opiskeluoikeutta"))
        val oid = opiskeluoikeus.oid.get
        val versio = opiskeluoikeus.versionumero.get

        getSupaVersio(oid, versio, MockUsers.paakayttaja) {
          verifyResponseStatusOk()
          val json = JsonMethods.parse(body)
          val kaikkiOidit = (json \ "kaikkiOidit").extract[List[String]]
          kaikkiOidit should contain(masterOppija.oid)
          kaikkiOidit should contain(slaveOppija.henkilö.oid)
        }
      }
    }

    "Käyttöoikeudet" - {
      "Pääkäyttäjä voi hakea opiskeluoikeuden version" in {
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(KoskiSpecificMockOppijat.amis)
        getSupaVersio(opiskeluoikeus.oid.get, 1, MockUsers.paakayttaja) {
          verifyResponseStatusOk()
        }
      }

      "OPH-katselija voi hakea opiskeluoikeuden version" in {
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(KoskiSpecificMockOppijat.amis)
        getSupaVersio(opiskeluoikeus.oid.get, 1, MockUsers.ophkatselija) {
          verifyResponseStatusOk()
        }
      }

      "OPH-katselija ilman luottamuksellisten tietojen oikeutta ei voi hakea opiskeluoikeuden versiota" in {
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(KoskiSpecificMockOppijat.amis)
        getSupaVersio(opiskeluoikeus.oid.get, 1, MockUsers.viranomainen) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Tavallinen virkailija ei voi hakea opiskeluoikeuden versiota" in {
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(KoskiSpecificMockOppijat.amis)
        getSupaVersio(opiskeluoikeus.oid.get, 1, MockUsers.kalle) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Organisaation palvelukäyttäjä ei voi hakea oman organisaationsa opiskeluoikeutta" in {
        val oppija = KoskiSpecificMockOppijat.amis
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(oppija)
        getSupaVersio(opiskeluoikeus.oid.get, 1, MockUsers.stadinAmmattiopistoPalvelukäyttäjä) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Organisaation palvelukäyttäjä ei voi hakea toisen organisaation opiskeluoikeutta" in {
        val oppija = KoskiSpecificMockOppijat.amis
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(oppija)
        getSupaVersio(opiskeluoikeus.oid.get, 1, MockUsers.omniaPalvelukäyttäjä) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }
      }

      "Kirjautumaton käyttäjä ei pääse rajapintaan" in {
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(KoskiSpecificMockOppijat.amis)
        get(s"api/supa/${opiskeluoikeus.oid.get}/1") {
          verifyResponseStatus(401, KoskiErrorCategory.unauthorized.notAuthenticated())
        }
      }
    }

    "Virhetilanteet" - {
      "Virheellinen opiskeluoikeuden OID palauttaa 400" in {
        getSupaVersio("virheellinen-oid", 1, MockUsers.paakayttaja) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.queryParam.virheellinenOpiskeluoikeusOid("Virheellinen oid: virheellinen-oid. Esimerkki oikeasta muodosta: 1.2.246.562.15.00000000001."))
        }
      }

      "Olematon opiskeluoikeuden OID palauttaa 404" in {
        getSupaVersio("1.2.246.562.15.99999999999", 1, MockUsers.paakayttaja) {
          verifyResponseStatus(404, KoskiErrorCategory.notFound.opiskeluoikeuttaEiLöydyTaiEiOikeuksia("Opiskeluoikeutta 1.2.246.562.15.99999999999 ei löydy tai käyttäjällä ei ole oikeutta sen katseluun"))
        }
      }

      "Olematon versio palauttaa 404" in {
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(KoskiSpecificMockOppijat.amis)
        getSupaVersio(opiskeluoikeus.oid.get, 999, MockUsers.paakayttaja) {
          verifyResponseStatus(404, KoskiErrorCategory.notFound.versiotaEiLöydy(s"Versiota 999 ei löydy opiskeluoikeuden ${opiskeluoikeus.oid.get} historiasta."))
        }
      }

      "Virheellinen versio (ei numero) palauttaa 400" in {
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(KoskiSpecificMockOppijat.amis)
        get(s"api/supa/opiskeluoikeus/${opiskeluoikeus.oid.get}/abc", headers = authHeaders(MockUsers.paakayttaja)) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.format.number("Invalid version : abc"))
        }
      }

      "Negatiivinen versio palauttaa 400" in {
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(KoskiSpecificMockOppijat.amis)
        getSupaVersio(opiskeluoikeus.oid.get, -1, MockUsers.paakayttaja) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.format.number("Invalid version : -1"))
        }
      }

      "SUPAn tukematon opiskeluoikeustyyppi palauttaa 404" in {
        // Esikoulun opiskeluoikeus ei ole SUPAn tukema tyyppi
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(KoskiSpecificMockOppijat.esikoululainen2025)
        getSupaVersio(opiskeluoikeus.oid.get, 1, MockUsers.paakayttaja) {
          verifyResponseStatus(404, KoskiErrorCategory.notFound.opiskeluoikeuttaEiLöydyTaiEiOikeuksia())
        }
      }

      "Mitätöidyn opiskeluoikeuden versio palauttaa 404" in {
        val opiskeluoikeusOid = runDbSync(
          sql"select oid from opiskeluoikeus where oppija_oid = ${KoskiSpecificMockOppijat.vainMitätöityjäOpiskeluoikeuksia.oid} and mitatoity = true".as[String],
          timeout = 5.seconds
        ).head
        opiskeluoikeusOid should not be empty

        getSupaVersio(opiskeluoikeusOid, 1, MockUsers.paakayttaja) {
          verifyResponseStatus(404, KoskiErrorCategory.notFound.opiskeluoikeuttaEiLöydyTaiEiOikeuksia(s"Opiskeluoikeutta $opiskeluoikeusOid ei löydy tai käyttäjällä ei ole oikeutta sen katseluun"))
        }
      }

      "Poistetun opiskeluoikeuden versio palauttaa 404" in {
        val opiskeluoikeusOid = runDbSync(
          sql"select oid from opiskeluoikeus where oppija_oid = ${KoskiSpecificMockOppijat.poistettuOpiskeluoikeus.oid} and poistettu = true".as[String],
          timeout = 5.seconds
        ).head
        opiskeluoikeusOid should not be empty

        getSupaVersio(opiskeluoikeusOid, 1, MockUsers.paakayttaja) {
          verifyResponseStatus(404, KoskiErrorCategory.notFound.opiskeluoikeuttaEiLöydyTaiEiOikeuksia(s"Opiskeluoikeutta $opiskeluoikeusOid ei löydy tai käyttäjällä ei ole oikeutta sen katseluun"))
        }
      }

      "Rikkinäisen historian opiskeluoikeuden versio palauttaa 500" in {
        val oppija = KoskiSpecificMockOppijat.uusiLukio
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(oppija).asInstanceOf[LukionOpiskeluoikeus]
        val oid = opiskeluoikeus.oid.get

        // Luo uusi versio päivittämällä opiskeluoikeutta
        val päivitettyOo = opiskeluoikeus.copy(arvioituPäättymispäivä = Some(java.time.LocalDate.now().plusYears(1)))
        putOpiskeluoikeus(päivitettyOo, oppija) {
          verifyResponseStatusOk()
        }

        // Hae opiskeluoikeuden id tietokannassa
        val opiskeluoikeusId = runDbSync(
          sql"select id from opiskeluoikeus where oppija_oid = ${KoskiSpecificMockOppijat.uusiLukio.oid}".as[Int],
          timeout = 5.seconds
        ).head
        opiskeluoikeusId should be > 0

        // Riko opiskeluoikeuden historiat, versioille > 1
        val updatedRows = runDbSync(
          sql"update opiskeluoikeushistoria set muutos = '{}'::json where opiskeluoikeus_id = $opiskeluoikeusId and versionumero > 1".as[Int],
          timeout = 5.seconds
        ).head
        updatedRows should be > 0

        // Hae versio 1, toimii edelleen
        getSupaVersio(oid, 1, MockUsers.paakayttaja) {
          verifyResponseStatusOk()
          val json = JsonMethods.parse(body)
          (json \ "opiskeluoikeus" \ "versionumero").extract[Int] should equal(1)
        }

        // Hae versio 2
        getSupaVersio(oid, 2, MockUsers.paakayttaja) {
          verifyResponseStatus(500, KoskiErrorCategory.internalError("Historiaversion deserialisointi epäonnistui"))
        }
      }
    }

    "Audit-lokitus" - {
      "Onnistunut haku kirjoittaa audit-lokiin" in {
        val oppija = KoskiSpecificMockOppijat.amis
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(oppija)
        val oid = opiskeluoikeus.oid.get
        val versio = opiskeluoikeus.versionumero.get

        AuditLogTester.clearMessages()

        getSupaVersio(oid, versio, MockUsers.paakayttaja) {
          verifyResponseStatusOk()
        }

        AuditLogTester.verifyLastAuditLogMessageForOperation(Map(
          "operation" -> "SUORITUSPALVELU_OPISKELUOIKEUS_HAKU",
          "target" -> Map(
            "oppijaHenkiloOid" -> oppija.oid,
            "opiskeluoikeusOid" -> oid,
            "opiskeluoikeusVersio" -> versio.toString
          )
        ))
      }

      "Epäonnistunut haku (ei oikeuksia) ei kirjoita audit-lokiin" in {
        val oppija = KoskiSpecificMockOppijat.amis
        val opiskeluoikeus = lastOpiskeluoikeusByHetu(oppija)

        AuditLogTester.clearMessages()

        getSupaVersio(opiskeluoikeus.oid.get, 1, MockUsers.stadinAmmattiopistoPalvelukäyttäjä) {
          verifyResponseStatus(403, KoskiErrorCategory.forbidden())
        }

        AuditLogTester.verifyNoAuditLogMessages()
      }

      "Epäonnistunut haku (olematon OID) ei kirjoita audit-lokiin" in {
        AuditLogTester.clearMessages()

        getSupaVersio("1.2.246.562.15.99999999999", 1, MockUsers.paakayttaja) {
          verifyResponseStatus(404)
        }

        AuditLogTester.verifyNoAuditLogMessages()
      }
    }
  }

  private def getSupaVersio[T](oid: String, versio: Int, user: KoskiMockUser)(f: => T): T = {
    get(s"api/supa/opiskeluoikeus/$oid/$versio", headers = authHeaders(user))(f)
  }
}
