package fi.oph.koski.servlet

import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.log.{LogUtils, RootLogTester}
import fi.oph.koski.KoskiHttpSpec
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

class CrossSiteRequestFilterSpec extends AnyFreeSpec with KoskiHttpSpec with Matchers {
  private val pyynnönOsoite = "virkailija.opintopolku.fi"
  private val omaOrigin = s"https://$pyynnönOsoite"

  private def syy(
    metodi: String = "POST",
    servletinPolku: String = "/koski/api/oppija",
    secFetchSite: Option[String] = None,
    secFetchMode: Option[String] = None,
    origin: Option[String] = None
  ): Option[String] =
    CrossSiteRequestFilter.hylkäyksenSyy(metodi, servletinPolku, secFetchSite, secFetchMode, origin, pyynnönOsoite)

  private def sallittu(
    metodi: String = "POST",
    servletinPolku: String = "/koski/api/oppija",
    secFetchSite: Option[String] = None,
    origin: Option[String] = None
  ): Boolean = syy(metodi, servletinPolku, secFetchSite, None, origin).isEmpty

  "Päätös" - {
    "Sec-Fetch-Site: vain saman originin ja käyttäjän itse aloittamat pyynnöt sallitaan" in {
      sallittu(secFetchSite = Some("same-origin")) should be(true)
      sallittu(secFetchSite = Some("none")) should be(true)
      sallittu(secFetchSite = Some("same-site")) should be(false)
      sallittu(secFetchSite = Some("cross-site")) should be(false)
    }

    "Sec-Fetch-Site ratkaisee, vaikka Origin olisi pyynnön oma osoite" in {
      sallittu(secFetchSite = Some("cross-site"), origin = Some(omaOrigin)) should be(false)
    }

    "Ilman Sec-Fetch-Site-otsaketta Originin pitää olla pyynnön oma osoite" in {
      sallittu(origin = Some(omaOrigin)) should be(true)
      sallittu(origin = Some("HTTPS://Virkailija.Opintopolku.fi")) should be(true)
      sallittu(origin = Some("https://evil.example.com")) should be(false)
      sallittu(origin = Some("https://opintopolku.fi")) should be(false)
      sallittu(origin = Some("https://virkailija.opintopolku.fi.evil.example.com")) should be(false)
      sallittu(origin = Some("https://virkailija.opintopolku.fi:8443")) should be(false)
      sallittu(origin = Some("null")) should be(false)
    }

    "Pyyntö ilman kumpaakaan otsaketta ei tule selaimesta, ja se sallitaan" in {
      sallittu() should be(true)
    }

    "Turvalliset metodit sallitaan aina" in {
      Seq("GET", "HEAD", "OPTIONS", "get").foreach { metodi =>
        sallittu(metodi = metodi, secFetchSite = Some("cross-site")) should be(true)
      }
      Seq("POST", "PUT", "DELETE", "PATCH", "post").foreach { metodi =>
        sallittu(metodi = metodi, secFetchSite = Some("cross-site")) should be(false)
      }
    }

    "CSP-raporttien vastaanotto on vapautettu" in {
      sallittu(servletinPolku = "/koski/api/frontendvalvonta", secFetchSite = Some("cross-site")) should be(true)
      sallittu(servletinPolku = "/koski/api/frontendvalvontax", secFetchSite = Some("cross-site")) should be(false)
    }
  }

  "Hylkäyksen syy kertoo, mikä tarkistus esti pyynnön" - {
    "Toinen sivusto" in {
      syy(secFetchSite = Some("cross-site"), secFetchMode = Some("navigate"), origin = Some("https://evil.example.com")) should be(Some(
        "selaimen mukaan pyyntö tuli toiselta sivustolta (Sec-Fetch-Site: cross-site, Sec-Fetch-Mode: navigate, Origin: https://evil.example.com)"
      ))
    }

    "Saman sivuston toinen alidomain" in {
      syy(secFetchSite = Some("same-site"), secFetchMode = Some("cors")) should be(Some(
        "selaimen mukaan pyyntö tuli saman sivuston toisesta palvelusta eli eri alidomainista (Sec-Fetch-Site: same-site, Sec-Fetch-Mode: cors, Origin: -)"
      ))
    }

    "Tuntematon Sec-Fetch-Site-arvo" in {
      syy(secFetchSite = Some("jotain-muuta")).get should startWith("selaimen mukaan pyyntö ei tullut Kosken omalta sivulta")
    }

    "Vieras Origin vanhalta selaimelta" in {
      syy(origin = Some("https://evil.example.com")) should be(Some(
        "Origin https://evil.example.com ei vastaa pyynnön osoitetta virkailija.opintopolku.fi"
      ))
    }
  }

  "Pyynnön osoitteesta jätetään oletusportti pois kuten Origin-otsakkeesta" in {
    CrossSiteRequestFilter.pyynnönOsoite("virkailija.opintopolku.fi", 443) should be("virkailija.opintopolku.fi")
    CrossSiteRequestFilter.pyynnönOsoite("virkailija.opintopolku.fi", 80) should be("virkailija.opintopolku.fi")
    CrossSiteRequestFilter.pyynnönOsoite("localhost", 7021) should be("localhost:7021")
  }

  "Tilaa muuttavat pyynnöt palvelimelle" - {
    val estetty = KoskiErrorCategory.forbidden.toiseltaSivustolta()
    val virheellinenOppija = "{}"

    "Toiselta sivustolta tuleva pyyntö estetään" in {
      Seq("cross-site", "same-site").foreach { site =>
        post("api/oppija", virheellinenOppija, authHeaders() ++ jsonContent ++ Map("Sec-Fetch-Site" -> site)) {
          verifyResponseStatus(403, estetty)
        }
      }
    }

    "Saman originin pyyntö menee läpi" in {
      post("api/oppija", virheellinenOppija, authHeaders() ++ jsonContent ++ Map("Sec-Fetch-Site" -> "same-origin")) {
        response.status should be(400)
      }
    }

    "Pyyntö ilman selaimen otsakkeita menee läpi" in {
      post("api/oppija", virheellinenOppija, authHeaders() ++ jsonContent) {
        response.status should be(400)
      }
    }

    "Vanhan selaimen pyyntö tarkistetaan Originista" in {
      val oma = baseUrl.stripSuffix("/koski")
      post("api/oppija", virheellinenOppija, authHeaders() ++ jsonContent ++ Map("Origin" -> oma)) {
        response.status should be(400)
      }
      post("api/oppija", virheellinenOppija, authHeaders() ++ jsonContent ++ Map("Origin" -> "https://evil.example.com")) {
        verifyResponseStatus(403, estetty)
      }
    }

    "Toisen sivuston lomake ei voi perua kansalaisen suostumusta" in {
      val kansalainen = kansalainenLoginHeaders(KoskiSpecificMockOppijat.vapaaSivistystyöOppivelvollinen.hetu.get).toMap
      post(
        "api/opiskeluoikeus/suostumuksenperuutus/1.2.246.562.15.00000000001",
        "",
        kansalainen ++ Map("Content-Type" -> "application/x-www-form-urlencoded", "Sec-Fetch-Site" -> "cross-site")
      ) {
        verifyResponseStatus(403, estetty)
      }
    }

    "Estetty pyyntö kirjataan lokiin syineen, henkilötunnus peitettynä" in {
      val hetu = KoskiSpecificMockOppijat.eero.hetu.get
      RootLogTester.clearMessages()
      post(
        s"api/luovutuspalvelu/kela/hetu/$hetu",
        "",
        Map("Sec-Fetch-Site" -> "cross-site", "Sec-Fetch-Mode" -> "navigate", "Origin" -> "https://evil.example.com")
      ) {
        verifyResponseStatus(403, estetty)
      }
      RootLogTester.getLogMessages.filter(_.startsWith("CSRF-suojaus")) should be(Seq(
        s"CSRF-suojaus esti pyynnön POST /koski/api/luovutuspalvelu/kela/hetu/${LogUtils.maskSensitiveInformation(hetu)}: " +
          "selaimen mukaan pyyntö tuli toiselta sivustolta (Sec-Fetch-Site: cross-site, Sec-Fetch-Mode: navigate, Origin: https://evil.example.com)"
      ))
      RootLogTester.getLogMessages.mkString should not include hetu
    }

    "Tarkistus koskee myös Valppaan rajapintoja" in {
      post("valpas/api/kuntailmoitus", "{}", authHeaders() ++ jsonContent ++ Map("Sec-Fetch-Site" -> "cross-site")) {
        verifyResponseStatus(403, estetty)
      }
    }
  }

  "Lukupyyntö toiselta sivustolta menee läpi" in {
    get("api/status/", headers = Map("Sec-Fetch-Site" -> "cross-site")) {
      verifyResponseStatusOk()
    }
  }
}
