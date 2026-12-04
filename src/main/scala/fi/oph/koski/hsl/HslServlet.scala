package fi.oph.koski.hsl

import fi.oph.koski.config.KoskiApplication
import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.luovutuspalvelu.{Luovutuspalvelukumppani, LuovutuspalveluXroadAuthenticationSupport, RequiresLuovutuspalvelu, SoapServlet}
import fi.oph.koski.servlet.NoCache

import scala.xml.{Elem, Node}

class HslServlet(implicit val application: KoskiApplication) extends SoapServlet with RequiresLuovutuspalvelu with LuovutuspalveluXroadAuthenticationSupport with NoCache {
  val kumppani: Luovutuspalvelukumppani = Luovutuspalvelukumppani.Hsl

  private val hslService = new HslService(application)

  post("/hsl") {
    val soapResp = (for {
      xml <- xmlBody
      hetu <- extractHetuHsl(xml)
      opiskeluoikeudet <- hslService.HslOpiskeluoikeudet(hetu)
    } yield hslBody(xml, opiskeluoikeudet)) match {
      case Right(soap) => soap
      case Left(status) => haltWithStatus(status)
    }

    writeXml(soapResp)
  }

  private def extractHetuHsl(soap: Elem) =
    (soap \\ "Envelope" \\ "Body" \\ "opintoOikeudetService" \\ "hetu")
      .headOption.map(_.text.trim)
      .toRight(KoskiErrorCategory.badRequest.validation.henkilötiedot.hetu("Hetu puuttuu"))

  private def hslBody(soap: Elem, resp: HslResponse): Node = {
    val jsonResponse = JsonSerializer.writeWithRoot(resp)
    replaceSoapBody(soap,
      <kns1:opintoOikeudetServiceResponse xmlns:kns1="http://docs.koski-xroad.fi/producer">
        <kns1:opintoOikeudet>
          {scala.xml.PCData(jsonResponse)}
        </kns1:opintoOikeudet>
      </kns1:opintoOikeudetServiceResponse>)
  }
}
