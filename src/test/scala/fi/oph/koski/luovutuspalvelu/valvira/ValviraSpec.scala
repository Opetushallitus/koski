package fi.oph.koski.luovutuspalvelu.valvira

import fi.oph.koski.KoskiHttpSpec
import fi.oph.koski.api.misc.OpiskeluoikeusTestMethodsAmmatillinen
import fi.oph.koski.documentation.AmmatillinenExampleData
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.log.{AccessLogTester, AuditLogTester}
import org.scalatest.BeforeAndAfterAll
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

import java.time.LocalDate

class ValviraSpec extends AnyFreeSpec with KoskiHttpSpec with OpiskeluoikeusTestMethodsAmmatillinen with Matchers with BeforeAndAfterAll {

  private val valviraCertificateHeaders: Headers = Map(
    "x-amzn-mtls-clientcert-subject" -> "CN=valvira",
    "x-amzn-mtls-clientcert-serial-number" -> "123",
    "x-amzn-mtls-clientcert-issuer" -> "CN=mock-issuer",
    "X-Forwarded-For" -> "0.0.0.0"
  )

  private val migriCertificateHeaders: Headers = Map(
    "x-amzn-mtls-clientcert-subject" -> "CN=migri",
    "x-amzn-mtls-clientcert-serial-number" -> "123",
    "x-amzn-mtls-clientcert-issuer" -> "CN=mock-issuer",
    "X-Forwarded-For" -> "0.0.0.0"
  )

  "ValviraSpec" - {
    "Yhdistää datat taulun sarakkeista jsoniin" - {
      "päättymispäivä" in {
       getHetu(KoskiSpecificMockOppijat.valviraaKiinnostavaTutkinto.hetu.get) {
         parseValviraOppija.opiskeluoikeudet.head.päättymispäivä should equal(Some(LocalDate.of(2016, 8, 1)))
       }
      }
      "serialisoituu kun päättymispäivää ei ole" in {
        getHetu(KoskiSpecificMockOppijat.valviraaKiinnostavaTutkintoKesken.hetu.get) {
          parseValviraOppija.opiskeluoikeudet.head.päättymispäivä should equal(None)
        }
      }
    }
    "Kutsuminen vaatii VALVIRA-käyttöoikeuden" in {
      getHetuWithHeaders(KoskiSpecificMockOppijat.amis.hetu.get, migriCertificateHeaders) {
        verifyResponseStatus(403, KoskiErrorCategory.forbidden())
      }
    }
    "Palauttaa 404 jos ei opintoja" in {
      getHetu(KoskiSpecificMockOppijat.eiKoskessa.hetu.get) {
        verifyResponseStatus(404, KoskiErrorCategory.notFound())
      }
    }
    "Palauttaa 404 jos opiskeluoikeus ei sisällä ammatillisen tutkinnon suorituksia" in {
      getHetu(KoskiSpecificMockOppijat.osittainenammattitutkinto.hetu.get) {
        verifyResponseStatus(404, KoskiErrorCategory.notFound())
      }
    }
    "Palauttaa 404 jos opiskeluoikeus sisältää vain ammatillisen tutkinnon suorituksia muilta kuin Valviran tutkintokoodeilta" in {
      getHetu(KoskiSpecificMockOppijat.erikoisammattitutkinto.hetu.get) {
        verifyResponseStatus(404, KoskiErrorCategory.notFound())
      }
    }
    "Palauttaa opiskeluoikeudesta vain ammatilliset Valviraa kiinnostavat tutkinnot" in {
      getHetu(KoskiSpecificMockOppijat.valviraaKiinnostavaTutkinto.hetu.get) {
        parseValviraOppija.opiskeluoikeudet.flatMap(_.suoritukset.map(_.koulutusmoduuli.tunniste.nimi.get.get("fi"))) should equal(
          List("Sosiaali- ja terveysalan perustutkinto")
        )
      }
    }
    "ei palauta ammatillisen koulutusvientikoulutuksen opiskeluoikeutta Valviralle" in {
      getHetu(KoskiSpecificMockOppijat.amisKoulutusvienti.hetu.get) {
        verifyResponseStatus(404, KoskiErrorCategory.notFound())
      }
    }
    "Palauttaa linkitettyjen oidien opinnot" in {
      putOpiskeluoikeus(AmmatillinenExampleData.sosiaaliJaTerveysalaOpiskeluoikeus(), KoskiSpecificMockOppijat.master) {
        putOpiskeluoikeus(AmmatillinenExampleData.sosiaaliJaTerveysalaOpiskeluoikeusKesken(alkupäivä = LocalDate.of(2016, 8, 2)), KoskiSpecificMockOppijat.slave.henkilö) {
         getHetu(KoskiSpecificMockOppijat.master.hetu.get) {
           parseValviraOppija.opiskeluoikeudet.flatMap(_.suoritukset.map(_.koulutusmoduuli.tunniste.nimi.get.get("fi"))) should equal(
             List("Sosiaali- ja terveysalan perustutkinto", "Sosiaali- ja terveysalan perustutkinto")
           )
         }
       }
      }
    }
    "Tuottaa oikean auditlogin" in {
      AuditLogTester.clearMessages()
      getHetu(KoskiSpecificMockOppijat.valviraaKiinnostavaTutkinto.hetu.get) {
        verifyResponseStatusOk()
        AuditLogTester.verifyLastAuditLogMessageForOperation(Map("operation" -> "OPISKELUOIKEUS_KATSOMINEN", "target" -> Map("oppijaHenkiloOid" -> KoskiSpecificMockOppijat.valviraaKiinnostavaTutkinto.oid)))
      }
    }
    "Hetu ei päädy lokiin" in {
      AccessLogTester.clearMessages()
      val maskedHetu = "******-****"
      getHetu(KoskiSpecificMockOppijat.valviraaKiinnostavaTutkinto.hetu.get) {
        verifyResponseStatusOk()
        AccessLogTester.getLatestMatchingAccessLog("/koski/api/luovutuspalvelu/valvira/") should include(maskedHetu)
      }
    }
  }

  def getHetu[A](hetu: String)(f: => A) = {
    get(s"api/luovutuspalvelu/valvira/$hetu", headers = valviraCertificateHeaders)(f)
  }

  def getHetuWithHeaders[A](hetu: String, headers: Headers)(f: => A) = {
    get(s"api/luovutuspalvelu/valvira/$hetu", headers = headers)(f)
  }

  def parseValviraOppija = {
    verifyResponseStatusOk()
    JsonSerializer.parse[ValviraOppija](body)
  }
}
