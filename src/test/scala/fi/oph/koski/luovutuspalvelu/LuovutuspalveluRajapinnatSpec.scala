package fi.oph.koski.luovutuspalvelu

import fi.oph.koski.KoskiHttpSpec
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.http.{ErrorMatcher, HttpStatus, KoskiErrorCategory}
import fi.oph.koski.koskiuser.{MockUser, MockUsers}
import fi.oph.koski.log.AuditLogTester
import org.scalatest.freespec.AnyFreeSpec

// Kaikki mTLS-varmenteella suojatut luovutuspalvelurajapinnat käyvät läpi saman RequiresLuovutuspalvelu-tarkistuksen.
// HSL:n X-Road-rajapinta testataan HslSpecissä.
class LuovutuspalveluRajapinnatSpec extends AnyFreeSpec with KoskiHttpSpec {

  private case class Kumppani(nimi: String, varmenne: String, käyttäjä: MockUser)

  private val kela = Kumppani("Kela", "CN=kela", MockUsers.kelaLaajatOikeudet)
  private val migri = Kumppani("Migri", "CN=migri", MockUsers.migriKäyttäjä)
  private val valvira = Kumppani("Valvira", "CN=valvira", MockUsers.valviraKäyttäjä)
  private val ytl = Kumppani("YTL", "CN=ytl", MockUsers.ytlKäyttäjä)
  private val sdg = Kumppani("SDG", "CN=sdg", MockUsers.kehaSdgKäyttäjä)
  private val suomiFi = Kumppani("Suomi.fi", "CN=dvv-suomifi", MockUsers.suomiFiKäyttäjä)
  private val oauth2 = Kumppani("OmaData OAuth2", "CN=oauth2client", MockUsers.omadataOAuth2Palvelukäyttäjä)
  private val kumppanit = List(kela, migri, valvira, ytl, sdg, suomiFi, oauth2)

  // Viranomainen, jolla on lukuoikeus mutta ei minkään kumppanin roolia
  private val viranomainenIlmanKumppanirooliaVarmenne = "CN=viranomainen-ilman-kela-roolia"

  private val hetu = KoskiSpecificMockOppijat.amis.hetu.get

  // kielto = None: OAuth2-rajapinnat palauttavat virheet OAuth2-muodossa, joka testataan OmaDataOAuth2BackendSpecissä
  private case class Rajapinta(nimi: String, kumppani: Kumppani, kielto: Option[HttpStatus], kutsu: Headers => (=> Unit) => Unit)

  private def postJson(path: String, json: String): Headers => (=> Unit) => Unit =
    headers => f => post(path, json, headers = headers ++ jsonContent)(f)

  private def getPath(path: String): Headers => (=> Unit) => Unit =
    headers => f => get(path, headers = headers)(f)

  private val rajapinnat = List(
    Rajapinta("Kela /hetu", kela, Some(KoskiErrorCategory.forbidden()), postJson("api/luovutuspalvelu/kela/hetu", s"""{"hetu":"$hetu"}""")),
    Rajapinta("Kela /hetut", kela, Some(KoskiErrorCategory.forbidden()), postJson("api/luovutuspalvelu/kela/hetut", s"""{"hetut":["$hetu"]}""")),
    Rajapinta("Kela /versiohistoria", kela, Some(KoskiErrorCategory.forbidden()), getPath("api/luovutuspalvelu/kela/versiohistoria/1.2.246.562.15.00000000001")),
    Rajapinta("Migri /hetu", migri, Some(KoskiErrorCategory.forbidden()), postJson("api/luovutuspalvelu/migri/hetu", s"""{"hetu":"$hetu"}""")),
    Rajapinta("Migri /oid", migri, Some(KoskiErrorCategory.forbidden()), postJson("api/luovutuspalvelu/migri/oid", s"""{"oid":"${KoskiSpecificMockOppijat.amis.oid}"}""")),
    Rajapinta("Migri /valinta/oid", migri, Some(KoskiErrorCategory.forbidden()), postJson("api/luovutuspalvelu/migri/valinta/oid", s"""{"oids":["${KoskiSpecificMockOppijat.amis.oid}"]}""")),
    Rajapinta("Migri /valinta/hetut", migri, Some(KoskiErrorCategory.forbidden()), postJson("api/luovutuspalvelu/migri/valinta/hetut", s"""{"hetut":["$hetu"]}""")),
    Rajapinta("Valvira", valvira, Some(KoskiErrorCategory.forbidden()), getPath(s"api/luovutuspalvelu/valvira/$hetu")),
    Rajapinta("YTL", ytl, Some(KoskiErrorCategory.forbidden.kiellettyKäyttöoikeus()), postJson("api/luovutuspalvelu/ytl/oppijat", s"""{"hetut":["$hetu"]}""")),
    Rajapinta("SDG", sdg, Some(KoskiErrorCategory.forbidden()), postJson("api/luovutuspalvelu/keha/sdg/hetu", s"""{"hetu":"$hetu"}""")),
    Rajapinta("Suomi.fi", suomiFi, Some(KoskiErrorCategory.forbidden()), postJson("api/luovutuspalvelu/suomifi/rekisteritiedot", s"""{"hetu":"$hetu"}""")),
    Rajapinta("OAuth2 resource server", oauth2, None, postJson("api/omadata-oauth2/resource-server", "{}")),
    Rajapinta("OAuth2 authorization server", oauth2, None, postJson("api/omadata-oauth2/authorization-server", "{}")),
  )

  private def varmenne(subject: String): Headers = Map(
    "x-amzn-mtls-clientcert-subject" -> subject,
    "x-amzn-mtls-clientcert-serial-number" -> "123",
    "x-amzn-mtls-clientcert-issuer" -> "CN=mock-issuer",
    "X-Forwarded-For" -> "0.0.0.0"
  )

  private def verifyKielletty(rajapinta: Rajapinta): Unit = rajapinta.kielto match {
    case Some(status) => verifyResponseStatus(403, status)
    case None => verifyResponseStatus(403)
  }

  private def verifyTunnistamaton(rajapinta: Rajapinta, status: HttpStatus): Unit = rajapinta.kielto match {
    case Some(_) => verifyResponseStatus(401, status)
    case None => verifyResponseStatus(401)
  }

  "Luovutuspalvelurajapinnat" - {
    rajapinnat.foreach { rajapinta =>
      rajapinta.nimi - {
        "vaatii varmenteen, vaikka käyttäjä tunnistettaisiin muuten" in {
          rajapinta.kutsu(authHeaders(MockUsers.paakayttaja)) {
            verifyTunnistamaton(rajapinta, KoskiErrorCategory.unauthorized.notAuthenticated())
          }
        }

        "hylkää tuntemattoman varmenteen" in {
          rajapinta.kutsu(varmenne("CN=example.com")) {
            verifyTunnistamaton(rajapinta, KoskiErrorCategory.unauthorized("Tuntematon varmenne"))
          }
        }

        "hylkää viranomaisen, jolla ei ole kumppanin roolia" in {
          rajapinta.kutsu(varmenne(viranomainenIlmanKumppanirooliaVarmenne)) {
            verifyKielletty(rajapinta)
          }
        }

        kumppanit.filterNot(_ == rajapinta.kumppani).foreach { muu =>
          s"hylkää kumppanin ${muu.nimi}" in {
            rajapinta.kutsu(varmenne(muu.varmenne)) {
              verifyKielletty(rajapinta)
            }
          }
        }
      }
    }
  }

  "Auditloki kirjataan kumppanin nimissä" - {
    def verifyAuditloki(kumppani: Kumppani, operaatio: String, oppijaOid: String): Unit =
      AuditLogTester.verifyLastAuditLogMessageForOperation(Map(
        "operation" -> operaatio,
        "user" -> Map("oid" -> kumppani.käyttäjä.oid),
        "target" -> Map("oppijaHenkiloOid" -> oppijaOid)
      ))

    "Kela" in {
      AuditLogTester.clearMessages()
      postJson("api/luovutuspalvelu/kela/hetu", s"""{"hetu":"$hetu"}""")(varmenne(kela.varmenne)) {
        verifyResponseStatusOk()
        verifyAuditloki(kela, "OPISKELUOIKEUS_KATSOMINEN", KoskiSpecificMockOppijat.amis.oid)
      }
    }

    "Valvira" in {
      val oppija = KoskiSpecificMockOppijat.valviraaKiinnostavaTutkinto
      AuditLogTester.clearMessages()
      getPath(s"api/luovutuspalvelu/valvira/${oppija.hetu.get}")(varmenne(valvira.varmenne)) {
        verifyResponseStatusOk()
        verifyAuditloki(valvira, "OPISKELUOIKEUS_KATSOMINEN", oppija.oid)
      }
    }

    "YTL" in {
      AuditLogTester.clearMessages()
      postJson("api/luovutuspalvelu/ytl/oppijat", s"""{"hetut":["$hetu"]}""")(varmenne(ytl.varmenne)) {
        verifyResponseStatusOk()
        verifyAuditloki(ytl, "OPISKELUOIKEUS_KATSOMINEN", KoskiSpecificMockOppijat.amis.oid)
      }
    }

    "SDG" in {
      AuditLogTester.clearMessages()
      postJson("api/luovutuspalvelu/keha/sdg/hetu", s"""{"hetu":"$hetu"}""")(varmenne(sdg.varmenne)) {
        verifyResponseStatusOk()
        verifyAuditloki(sdg, "SDG_OPISKELUOIKEUS_HAKU", KoskiSpecificMockOppijat.amis.oid)
      }
    }

    "Suomi.fi" in {
      AuditLogTester.clearMessages()
      postJson("api/luovutuspalvelu/suomifi/rekisteritiedot", s"""{"hetu":"$hetu"}""")(varmenne(suomiFi.varmenne)) {
        verifyResponseStatusOk()
        verifyAuditloki(suomiFi, "KANSALAINEN_SUOMIFI_KATSOMINEN", KoskiSpecificMockOppijat.amis.oid)
      }
    }
  }

  // Kela ja Suomi.fi tarkistavat hetun kokonaan, Migri ja SDG vain muodon. Erojen yhtenäistäminen muuttaisi
  // kumppaneille näkyvää vastausta, joten ne on lukittu tähän.
  "Hetun tarkistus" - {
    val virheellinenMuoto = "123"
    val virheellinenTarkistusmerkki = "230305A015A"

    val hetuRajapinnat = List(
      kela -> "api/luovutuspalvelu/kela/hetu",
      migri -> "api/luovutuspalvelu/migri/hetu",
      sdg -> "api/luovutuspalvelu/keha/sdg/hetu",
      suomiFi -> "api/luovutuspalvelu/suomifi/rekisteritiedot",
    )

    hetuRajapinnat.foreach { case (kumppani, path) =>
      s"${kumppani.nimi} hylkää väärämuotoisen hetun" in {
        postJson(path, s"""{"hetu":"$virheellinenMuoto"}""")(varmenne(kumppani.varmenne)) {
          verifyResponseStatus(400, ErrorMatcher.regex(KoskiErrorCategory.badRequest.validation.henkilötiedot.hetu, ".*".r))
        }
      }
    }

    List(kela -> "api/luovutuspalvelu/kela/hetu", suomiFi -> "api/luovutuspalvelu/suomifi/rekisteritiedot").foreach { case (kumppani, path) =>
      s"${kumppani.nimi} hylkää hetun, jonka tarkistusmerkki on väärä" in {
        postJson(path, s"""{"hetu":"$virheellinenTarkistusmerkki"}""")(varmenne(kumppani.varmenne)) {
          verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.henkilötiedot.hetu(s"Virheellinen tarkistusmerkki hetussa: $virheellinenTarkistusmerkki"))
        }
      }
    }

    "Migri palauttaa 404 hetulle, jonka tarkistusmerkki on väärä" in {
      postJson("api/luovutuspalvelu/migri/hetu", s"""{"hetu":"$virheellinenTarkistusmerkki"}""")(varmenne(migri.varmenne)) {
        verifyResponseStatus(404, ErrorMatcher.regex(KoskiErrorCategory.notFound.oppijaaEiLöydyTaiEiOikeuksia, ".*".r))
      }
    }

    "SDG palauttaa 404 hetulle, jonka tarkistusmerkki on väärä" in {
      postJson("api/luovutuspalvelu/keha/sdg/hetu", s"""{"hetu":"$virheellinenTarkistusmerkki"}""")(varmenne(sdg.varmenne)) {
        verifyResponseStatus(404, KoskiErrorCategory.notFound.oppijaaEiLöydyHetulla())
      }
    }
  }
}
