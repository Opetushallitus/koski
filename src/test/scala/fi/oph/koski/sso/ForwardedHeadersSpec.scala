package fi.oph.koski.sso

import fi.oph.koski.KoskiHttpSpec
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

class ForwardedHeadersSpec extends AnyFreeSpec with KoskiHttpSpec with Matchers {
  "Uudelleenohjauksen osoite otetaan Host-otsakkeesta, ei asiakkaan ilmoittamasta isäntänimestä" - {
    Seq(
      "X-Forwarded-Host" -> "evil.example.com",
      "Forwarded" -> "host=evil.example.com"
    ).foreach { case (otsake, arvo) =>
      otsake in {
        get("", headers = authHeaders() ++ Map(otsake -> arvo)) {
          response.status should be(302)
          response.header("Location") should be(s"$baseUrl/virkailija")
        }
      }
    }
  }

  "X-Forwarded-Proto otetaan edelleen huomioon" in {
    get("", headers = authHeaders() ++ Map("X-Forwarded-Proto" -> "https")) {
      response.status should be(302)
      response.header("Location") should be(s"${baseUrl.replaceFirst("^http:", "https:")}/virkailija")
    }
  }
}
