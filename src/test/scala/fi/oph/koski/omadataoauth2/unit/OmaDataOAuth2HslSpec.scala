package fi.oph.koski.omadataoauth2.unit

import fi.oph.koski.KoskiApplicationForTests
import fi.oph.koski.henkilo.{Hetu, KoskiSpecificMockOppijat, OppijaHenkilö}
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.koskiuser.MockUsers
import fi.oph.koski.log.AuditLogTester
import fi.oph.koski.omadataoauth2.OmaDataOAuth2Security.createChallengeAndVerifier
import fi.oph.koski.omadataoauth2.{OAuth2ErrorResponse, OmaDataOAuth2HslOpiskeluoikeudet}
import fi.oph.koski.fixture.FixtureCreator
import org.json4s.{Diff, JArray, JNothing, JObject, JString, JValue}
import org.json4s.jackson.JsonMethods
import org.json4s.jackson.JsonMethods.compact

import scala.util.{Failure, Success, Try}
import scala.xml.{Utility, XML}

class OmaDataOAuth2HslSpec extends OmaDataOAuth2TestBase {
  private val hslKäyttäjä = MockUsers.omadataOAuth2HslPalvelukäyttäjä
  private val hslScope = "HENKILOTIEDOT_OPPIJANUMERO HENKILOTIEDOT_SYNTYMAAIKA OPISKELUOIKEUDET_HSL"

  "OPISKELUOIKEUDET_HSL" - {
    "palauttaa kaikille testioppijoille samat henkilö- ja opiskeluoikeustiedot kuin palveluväylän HSL-rajapinta" in {
      val oppijat = KoskiSpecificMockOppijat.defaultOppijat.map(_.henkilö).filter(_.hetu.nonEmpty).distinctBy(_.hetu)
      val alku = System.currentTimeMillis()
      val tulokset = oppijat.map(oppija => s"${oppija.etunimet} ${oppija.sukunimi} (${oppija.oid})" -> vertaaPalveluväylään(oppija))
      info(s"${oppijat.length} oppijaa, ${(System.currentTimeMillis() - alku) / 1000} s")
      tulokset.collect { case (nimi, Vertailu(_, piilotettu, _)) if piilotettu.nonEmpty => info(s"Vertailusta poistettu, $nimi: ${piilotettu.mkString(", ")}") }
      tulokset.collect { case (nimi, Vertailu(_, _, Some(virheet))) => info(s"Molemmat virheitä, $nimi: $virheet") }

      val erot = tulokset.collect { case (nimi, Vertailu(Some(ero), _, _)) => s"$nimi: $ero" }
      withClue(erot.mkString("\n", "\n", "\n")) {
        erot.length should equal(0)
      }
    }

    // TODO TOR-2495: Varmistettava HSL:n kanssa, että nämä erot palveluväylään ovat hyväksyttäviä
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

    "piilottaa korkeakoulun lukuvuosimaksutiedot, toisin kuin palveluväylä" in {
      val oppija = KoskiSpecificMockOppijat.virtaOppija
      val palveluväylänVastaus = haePalveluväylästä(oppija)
      val oauth2Vastaus = haeOAuth2Rajapinnasta(oppija)

      (palveluväylänVastaus \\ "maksetutLukuvuosimaksut") should not equal(JObject())
      (oauth2Vastaus \\ "maksetutLukuvuosimaksut") should equal(JObject())
      (oauth2Vastaus \ "opiskeluoikeudet") should equal(ilmanLukuvuosimaksuja(palveluväylänVastaus \ "opiskeluoikeudet"))
    }

    "palauttaa tyhjän listan oppijalle, jolla on vain kielitutkintoja, kun palveluväylä palauttaa notFound" in {
      val oppija = KoskiSpecificMockOppijat.lahdejarjestelmanPurku
      palveluväylänVastaus(oppija).left.toOption.get should startWith(palveluväylänNotFound)
      (haeOAuth2Rajapinnasta(oppija) \ "opiskeluoikeudet") should equal(JArray(Nil))
    }

    "palauttaa tokenin tiedot suostumuksen päättymispäivän sijaan" in {
      val data = JsonSerializer.parse[OmaDataOAuth2HslOpiskeluoikeudet](JsonMethods.compact(haeOAuth2Rajapinnasta(KoskiSpecificMockOppijat.markkanen)))
      data.tokenInfo.scope should equal(hslScope)
    }

    "audit-logitetaan" in {
      val oppija = KoskiSpecificMockOppijat.markkanen
      val token = createAuthorizationAndToken(oppija, createChallengeAndVerifier(), hslScope, hslKäyttäjä)

      AuditLogTester.clearMessages()

      postResourceServer(token) {
        verifyResponseStatusOk()
        AuditLogTester.verifyOnlyAuditLogMessageForOperation(Map(
          "operation" -> "OAUTH2_KATSOMINEN_HSL",
          "target" -> Map(
            "oppijaHenkiloOid" -> oppija.oid,
            "omaDataKumppani" -> hslKäyttäjä.username,
            "omaDataOAuth2Scope" -> hslScope
          ),
        ))
      }
    }

    "ei ole muiden clientien käytettävissä" in {
      val käyttäjä = MockUsers.omadataOAuth2KaikkiOikeudetPalvelukäyttäjä
      val pkce = createChallengeAndVerifier()
      val code = createAuthorization(KoskiSpecificMockOppijat.markkanen, pkce.challenge, hslScope, käyttäjä)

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
        scope = hslScope,
        codeChallenge = pkce.challenge,
        redirectUri = validRedirectUri
      ).isRight should be(true)

      val token = KoskiApplicationForTests.omaDataOAuth2Repository.createAccessTokenForCode(
          code,
          hslKäyttäjä.username,
          pkce.challenge,
          Some(validRedirectUri),
          hslScope.split(" ").toSet
        ).getOrElse(throw new Error("Internal error"))
        .accessToken

      postResourceServer(token) {
        verifyResponseStatus(404)
      }
    }
  }

  private case class Vertailu(ero: Option[String], piilotettu: List[String] = Nil, molemmatVirheitä: Option[String] = None)

  private def vertaaPalveluväylään(oppija: OppijaHenkilö): Vertailu =
    Try((palveluväylänVastaus(oppija), oauth2Vastaus(oppija))) match {
      case Failure(e) => Vertailu(Some(s"poikkeus: ${e.getMessage.take(300)}"))
      case Success((Left(palveluväylänVirhe), Left(oauth2Virhe))) =>
        Vertailu(None, molemmatVirheitä = Some(s"palveluväylä: $palveluväylänVirhe, OAuth2: $oauth2Virhe"))
      case Success((Left(palveluväylänVirhe), Right(oauth2Vastaus)))
        if palveluväylänVirhe.startsWith(palveluväylänNotFound) && (oauth2Vastaus \ "opiskeluoikeudet") == JArray(Nil) =>
        Vertailu(None, piilotettu = List("palveluväylä notFound, OAuth2 tyhjä lista"))
      case Success((Left(palveluväylänVirhe), Right(oauth2Vastaus))) =>
        Vertailu(Some(s"palveluväylä: $palveluväylänVirhe, OAuth2: 200 ${compact(oauth2Vastaus \ "opiskeluoikeudet").take(300)}"))
      case Success((Right(_), Left(oauth2Virhe))) =>
        Vertailu(Some(s"palveluväylä: 200, OAuth2: $oauth2Virhe"))
      case Success((Right(palveluväylänVastaus), Right(oauth2Vastaus))) =>
        val oauth2Opiskeluoikeudet = oauth2Vastaus \ "opiskeluoikeudet"
        val alkuperäiset = palveluväylänVastaus \ "opiskeluoikeudet"
        val ilmanOppimääriä = piilotaKeskeneräisetPerusopetuksenOppimäärät(alkuperäiset, oauth2Opiskeluoikeudet)
        val palveluväylänOpiskeluoikeudet = ilmanLukuvuosimaksuja(ilmanOppimääriä)
        val piilotettu = List(
          Option.when(ilmanOppimääriä != alkuperäiset)("keskeneräinen perusopetuksen oppimäärä"),
          Option.when(palveluväylänOpiskeluoikeudet != ilmanOppimääriä)("lukuvuosimaksut")
        ).flatten
        val ero = List(
          Option.when((oauth2Vastaus \ "henkilö" \ "oid") != (palveluväylänVastaus \ "henkilö" \ "oid"))("henkilö.oid eroaa"),
          Option.when((oauth2Vastaus \ "henkilö" \ "syntymäaika") != odotettuSyntymäaika(oppija, palveluväylänVastaus))(
            s"syntymäaika: palveluväylä ${compact(palveluväylänVastaus \ "henkilö" \ "syntymäaika")}, OAuth2 ${compact(oauth2Vastaus \ "henkilö" \ "syntymäaika")}"
          ),
          Option.when(oauth2Opiskeluoikeudet != palveluväylänOpiskeluoikeudet) {
            val Diff(muuttunut, lisätty, poistettu) = palveluväylänOpiskeluoikeudet diff oauth2Opiskeluoikeudet
            s"opiskeluoikeudet: muuttunut ${compact(muuttunut).take(300)}, vain OAuth2:ssa ${compact(lisätty).take(300)}, vain palveluväylässä ${compact(poistettu).take(300)}"
          }
        ).flatten
        Vertailu(Option.when(ero.nonEmpty)(ero.mkString("; ")), piilotettu)
    }

  private def vastausTaiVirhe: Either[String, JValue] =
    if (response.status == 200) Right(JsonMethods.parse(response.body)) else Left(s"${response.status} ${response.body.replaceAll("\\s+", " ").take(200)}")

  private val perusopetuksenOppimäärä = "perusopetuksenoppimaara"
  private val palveluväylänNotFound = "500 notFound.oppijaaEiLöydyTaiEiOikeuksia"

  // Palveluväylä ei piilota keskeneräistä perusopetuksen oppimäärää; poistetaan se vertailusta, jos OAuth2 on piilottanut sen
  private def piilotaKeskeneräisetPerusopetuksenOppimäärät(palveluväylänOpiskeluoikeudet: JValue, oauth2Opiskeluoikeudet: JValue): JValue =
    (palveluväylänOpiskeluoikeudet, oauth2Opiskeluoikeudet) match {
      case (JArray(palveluväylä), JArray(oauth2)) if palveluväylä.length == oauth2.length =>
        JArray(palveluväylä.zip(oauth2).map { case (pvOo, oauth2Oo) =>
          if (opiskeluoikeudenSuoritustyypit(pvOo).contains(perusopetuksenOppimäärä) && !opiskeluoikeudenSuoritustyypit(oauth2Oo).contains(perusopetuksenOppimäärä)) {
            pvOo.transformField { case ("suoritukset", JArray(suoritukset)) =>
              ("suoritukset", JArray(suoritukset.filterNot(s => (s \ "tyyppi" \ "koodiarvo") == JString(perusopetuksenOppimäärä))))
            }
          } else {
            pvOo
          }
        })
      case _ => palveluväylänOpiskeluoikeudet
    }

  private def ilmanLukuvuosimaksuja(opiskeluoikeudet: JValue): JValue =
    opiskeluoikeudet.removeField(_._1 == "maksetutLukuvuosimaksut")

  private def opiskeluoikeudenSuoritustyypit(opiskeluoikeus: JValue): List[String] =
    (opiskeluoikeus \ "suoritukset").children.collect(s => s \ "tyyppi" \ "koodiarvo" match { case JString(koodiarvo) => koodiarvo })

  // Palveluväylä palauttaa vain ONR:ään tallennetun syntymäajan; OAuth2 päättelee sen puuttuessa hetusta kuten muutkin OAuth2-scopet
  private def odotettuSyntymäaika(oppija: OppijaHenkilö, palveluväylänVastaus: JValue): JValue =
    palveluväylänVastaus \ "henkilö" \ "syntymäaika" match {
      case JNothing => JString(masterinHetu(oppija).flatMap(Hetu.toBirthday).get.toString)
      case syntymäaika => syntymäaika
    }

  private def masterinHetu(oppija: OppijaHenkilö): Option[String] =
    KoskiApplicationForTests.henkilöRepository.findByHetuOrCreateIfInYtrOrVirta(oppija.hetu.get).flatMap(_.hetu)

  private def suoritustyypit(vastaus: JValue): List[List[String]] =
    (vastaus \ "opiskeluoikeudet").children.map(opiskeluoikeudenSuoritustyypit)

  private def haeOAuth2Rajapinnasta(oppija: OppijaHenkilö): JValue =
    oauth2Vastaus(oppija).fold(virhe => fail(virhe), identity)

  private def oauth2Vastaus(oppija: OppijaHenkilö): Either[String, JValue] =
    Try(createAuthorizationAndToken(oppija, createChallengeAndVerifier(), hslScope, hslKäyttäjä)).toEither.left
      .map(e => s"tokenin luonti epäonnistui: ${e.getMessage.take(200)}")
      .flatMap(token => postResourceServer(token)(vastausTaiVirhe))

  private def haePalveluväylästä(oppija: OppijaHenkilö): JValue =
    palveluväylänVastaus(oppija).fold(virhe => fail(virhe), identity)

  private def palveluväylänVastaus(oppija: OppijaHenkilö): Either[String, JValue] = {
    val mydata = KoskiApplicationForTests.mydataRepository
    // HslSpec olettaa, ettei testioppijoilla ole valmiiksi HSL-suostumusta, eikä resetFixtures poista suostumuksia
    val lisätytSuostumukset = KoskiApplicationForTests.henkilöRepository.findByHetuOrCreateIfInYtrOrVirta(oppija.hetu.get)
      .map(_.oid)
      .filterNot(oid => mydata.getAll(oid).exists(_.asiakas == "hsl"))
    lisätytSuostumukset.foreach(mydata.create(_, "hsl"))
    try {
      post("api/palveluvayla/hsl", body = soapRequest(oppija.hetu.get), headers = mockSecurityServerHeader) {
        if (response.status == 200) {
          val opintoOikeudet = Utility.trim(XML.loadString(response.body)) \ "Body" \ "opintoOikeudetServiceResponse" \ "opintoOikeudet"
          Right(JsonMethods.parse(opintoOikeudet.text))
        } else {
          Left(s"${response.status} ${(XML.loadString(response.body) \\ "faultstring").text.trim.take(200)}")
        }
      }
    } finally {
      lisätytSuostumukset.foreach(mydata.delete(_, "hsl"))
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
