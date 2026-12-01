package fi.oph.koski.omadataoauth2.unit

import fi.oph.koski.KoskiApplicationForTests
import fi.oph.koski.henkilo.{Hetu, KoskiSpecificMockOppijat, OppijaHenkilö}
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.koskiuser.MockUsers
import fi.oph.koski.log.AuditLogTester
import fi.oph.koski.omadataoauth2.OmaDataOAuth2Security.createChallengeAndVerifier
import fi.oph.koski.omadataoauth2.{OAuth2ErrorResponse, OmaDataOAuth2OpiskeluoikeuksienPerustiedot}
import fi.oph.koski.fixture.FixtureCreator
import org.json4s.{JNothing, JString, JValue}
import org.json4s.jackson.JsonMethods

import scala.xml.{Utility, XML}

class OmaDataOAuth2PerustiedotSpec extends OmaDataOAuth2TestBase {
  private val hslKäyttäjä = MockUsers.omadataOAuth2HslPalvelukäyttäjä
  private val perustiedotScope = "HENKILOTIEDOT_OPPIJANUMERO HENKILOTIEDOT_SYNTYMAAIKA OPISKELUOIKEUDET_PERUSTIEDOT"

  "OPISKELUOIKEUDET_PERUSTIEDOT" - {
    "palauttaa samat henkilö- ja opiskeluoikeustiedot kuin palveluväylän HSL-rajapinta" - {
      List(
        KoskiSpecificMockOppijat.markkanen,
        KoskiSpecificMockOppijat.ammattilainen,
        KoskiSpecificMockOppijat.amis,
        KoskiSpecificMockOppijat.reformitutkinto,
        KoskiSpecificMockOppijat.osittainenAmmattitutkintoUseastaTutkinnostaKesken,
        KoskiSpecificMockOppijat.aikuisOpiskelijaMuuRahoitus,
        KoskiSpecificMockOppijat.dippainssi,
        KoskiSpecificMockOppijat.uusiLukio,
        KoskiSpecificMockOppijat.europeanSchoolOfHelsinki,
        KoskiSpecificMockOppijat.internationalschool,
        KoskiSpecificMockOppijat.ylioppilasLukiolainen,
      ).foreach { oppija =>
        s"${oppija.etunimet} ${oppija.sukunimi} (${oppija.oid})" in {
          val palveluväylänVastaus = haePalveluväylästä(oppija)
          val oauth2Vastaus = haeOAuth2Rajapinnasta(oppija)

          (oauth2Vastaus \ "henkilö" \ "oid") should equal(palveluväylänVastaus \ "henkilö" \ "oid")
          (oauth2Vastaus \ "henkilö" \ "syntymäaika") should equal(odotettuSyntymäaika(oppija, palveluväylänVastaus))
          (oauth2Vastaus \ "opiskeluoikeudet") should equal(palveluväylänVastaus \ "opiskeluoikeudet")
        }
      }
    }

    // TODO TOR-2495: Varmistettava HSL:n kanssa, että tämä ero palveluväylään on hyväksyttävä
    "piilottaa keskeneräisen perusopetuksen oppimäärän suorituksen, toisin kuin palveluväylä" in {
      val oppija = KoskiSpecificMockOppijat.ysiluokkalainen
      val palveluväylänVastaus = haePalveluväylästä(oppija)
      val oauth2Vastaus = haeOAuth2Rajapinnasta(oppija)

      suoritustyypit(palveluväylänVastaus) should equal(List(List("perusopetuksenoppimaara", "perusopetuksenvuosiluokka", "perusopetuksenvuosiluokka")))
      suoritustyypit(oauth2Vastaus) should equal(List(List("perusopetuksenvuosiluokka", "perusopetuksenvuosiluokka")))
      (oauth2Vastaus \ "opiskeluoikeudet").removeField(_._1 == "suoritukset") should equal(
        (palveluväylänVastaus \ "opiskeluoikeudet").removeField(_._1 == "suoritukset")
      )
    }

    "palauttaa tokenin tiedot suostumuksen päättymispäivän sijaan" in {
      val data = JsonSerializer.parse[OmaDataOAuth2OpiskeluoikeuksienPerustiedot](JsonMethods.compact(haeOAuth2Rajapinnasta(KoskiSpecificMockOppijat.markkanen)))
      data.tokenInfo.scope should equal(perustiedotScope)
    }

    "audit-logitetaan" in {
      val oppija = KoskiSpecificMockOppijat.markkanen
      val token = createAuthorizationAndToken(oppija, createChallengeAndVerifier(), perustiedotScope, hslKäyttäjä)

      AuditLogTester.clearMessages()

      postResourceServer(token) {
        verifyResponseStatusOk()
        AuditLogTester.verifyOnlyAuditLogMessageForOperation(Map(
          "operation" -> "OAUTH2_KATSOMINEN_PERUSTIEDOT",
          "target" -> Map(
            "oppijaHenkiloOid" -> oppija.oid,
            "omaDataKumppani" -> hslKäyttäjä.username,
            "omaDataOAuth2Scope" -> perustiedotScope
          ),
        ))
      }
    }

    "ei ole muiden clientien käytettävissä" in {
      val käyttäjä = MockUsers.omadataOAuth2KaikkiOikeudetPalvelukäyttäjä
      val pkce = createChallengeAndVerifier()
      val code = createAuthorization(KoskiSpecificMockOppijat.markkanen, pkce.challenge, perustiedotScope, käyttäjä)

      postAuthorizationServerClientIdFromUsername(
        käyttäjä,
        code = Some(code),
        codeVerifier = Some(pkce.verifier),
        redirectUri = Some(validRedirectUri)
      ) {
        verifyResponseStatus(400)
        val result = JsonSerializer.parse[OAuth2ErrorResponse](response.body)
        result.error should be("invalid_scope")
        result.error_description.get should include(s"exceeds the rights granted to the client ${käyttäjä.username}")
      }
    }

    "palauttaa 404, kun oppijaa ei löydy" in {
      val pkce = createChallengeAndVerifier()
      val code = "hsl-olematon-oppija"

      KoskiApplicationForTests.omaDataOAuth2Repository.create(
        code = code,
        oppijaOid = FixtureCreator.generateOppijaOid(999999977),
        clientId = hslKäyttäjä.username,
        scope = perustiedotScope,
        codeChallenge = pkce.challenge,
        redirectUri = validRedirectUri
      ).isRight should be(true)

      val token = KoskiApplicationForTests.omaDataOAuth2Repository.createAccessTokenForCode(
          code,
          hslKäyttäjä.username,
          pkce.challenge,
          Some(validRedirectUri),
          perustiedotScope.split(" ").toSet
        ).getOrElse(throw new Error("Internal error"))
        .accessToken

      postResourceServer(token) {
        verifyResponseStatus(404)
      }
    }
  }

  // Palveluväylä palauttaa vain ONR:ään tallennetun syntymäajan; OAuth2 päättelee sen puuttuessa hetusta kuten muutkin OAuth2-scopet
  private def odotettuSyntymäaika(oppija: OppijaHenkilö, palveluväylänVastaus: JValue): JValue =
    palveluväylänVastaus \ "henkilö" \ "syntymäaika" match {
      case JNothing => JString(oppija.hetu.flatMap(Hetu.toBirthday).get.toString)
      case syntymäaika => syntymäaika
    }

  private def suoritustyypit(vastaus: JValue): List[List[String]] =
    (vastaus \ "opiskeluoikeudet").children.map(oo =>
      (oo \ "suoritukset").children.collect(s => s \ "tyyppi" \ "koodiarvo" match { case JString(koodiarvo) => koodiarvo })
    )

  private def haeOAuth2Rajapinnasta(oppija: OppijaHenkilö): JValue = {
    val token = createAuthorizationAndToken(oppija, createChallengeAndVerifier(), perustiedotScope, hslKäyttäjä)
    postResourceServer(token) {
      verifyResponseStatusOk()
      JsonMethods.parse(response.body)
    }
  }

  private def haePalveluväylästä(oppija: OppijaHenkilö): JValue = {
    KoskiApplicationForTests.mydataRepository.create(oppija.oid, "hsl")
    post("api/palveluvayla/hsl", body = soapRequest(oppija.hetu.get), headers = mockSecurityServerHeader) {
      verifyResponseStatusOk()
      val opintoOikeudet = Utility.trim(XML.loadString(response.body)) \ "Body" \ "opintoOikeudetServiceResponse" \ "opintoOikeudet"
      JsonMethods.parse(opintoOikeudet.text)
    }
  }

  private def postResourceServer[T](token: String)(f: => T): T =
    post(
      uri = "api/omadata-oauth2/resource-server",
      headers = certificateHeaders(hslKäyttäjä) ++ Map("Authorization" -> s"Bearer ${token}")
    )(f)

  private val mockSecurityServerHeader = Map(
    "x-amzn-mtls-clientcert-subject" -> "CN=liityntapalvelin",
    "x-amzn-mtls-clientcert-serial-number" -> "123",
    "x-amzn-mtls-clientcert-issuer" -> "CN=mock-issuer",
    "X-Forwarded-For" -> "0.0.0.0",
    "Content-type" -> "text/xml"
  )

  private def soapRequest(hetu: String) =
    <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:xro="http://x-road.eu/xsd/xroad.xsd" xmlns:id="http://x-road.eu/xsd/identifiers" xmlns:prod="http://docs.koski-xroad.fi/producer">
      <soapenv:Header>
        <xro:protocolVersion>4.0</xro:protocolVersion>
        <xro:issue>issue #123</xro:issue>
        <xro:id>ID123456</xro:id>
        <xro:userId>123456789</xro:userId>
        <xro:service id:objectType="SERVICE">
          <id:xRoadInstance>FI-TEST</id:xRoadInstance>
          <id:memberClass>GOV</id:memberClass>
          <id:memberCode>2769790-1</id:memberCode>
          <id:subsystemCode>koski</id:subsystemCode>
          <id:serviceCode>opintoOikeudetService</id:serviceCode>
          <id:serviceVersion>v1</id:serviceVersion>
        </xro:service>
        <xro:client id:objectType="SUBSYSTEM">
          <id:xRoadInstance>FI-TEST</id:xRoadInstance>
          <id:memberClass>GOV</id:memberClass>
          <id:memberCode>000000-1</id:memberCode>
          <id:subsystemCode>TestSystem</id:subsystemCode>
          <id:subsystemCode>testService</id:subsystemCode>
        </xro:client>
      </soapenv:Header>
      <soapenv:Body>
        <kns1:opintoOikeudetService>
          <kns1:hetu>
            {hetu}
          </kns1:hetu>
        </kns1:opintoOikeudetService>
      </soapenv:Body>
    </soapenv:Envelope>.toString()
}
