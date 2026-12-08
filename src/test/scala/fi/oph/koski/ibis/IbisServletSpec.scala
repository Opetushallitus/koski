package fi.oph.koski.ibis

import fi.oph.koski.{KoskiApplicationForTests, KoskiHttpSpec}
import fi.oph.koski.api.misc.PutOpiskeluoikeusTestMethods
import fi.oph.koski.documentation.ExamplesIBDiploma
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.koskiuser.{MockUsers, UserWithPassword}
import fi.oph.koski.schema.{IBDiplomaOpiskeluoikeus, IBOpiskeluoikeus}
import fi.oph.koski.tiedonsiirto.{Tiedonsiirrot, TiedonsiirtoRivi}
import org.json4s.JsonAST.{JObject, JString}
import org.scalatest.BeforeAndAfterAll
import org.scalatest.freespec.AnyFreeSpec

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import scala.io.Source

class IbisServletSpec extends AnyFreeSpec with KoskiHttpSpec with PutOpiskeluoikeusTestMethods[IBOpiskeluoikeus] with BeforeAndAfterAll {
  override def tag = implicitly[reflect.runtime.universe.TypeTag[IBOpiskeluoikeus]]
  override def defaultOpiskeluoikeus: IBOpiskeluoikeus = ibKoulutus
  // IB Diplomien oppilaitos on IBO, johon oletuskäyttäjällä kallella ei ole oikeuksia.
  override def defaultUser = MockUsers.paakayttaja

  override protected def beforeAll(): Unit = {
    super.beforeAll()
    resetFixtures()
  }

  private val tunniste = "new123"
  private lazy val ibKoulutus = ExamplesIBDiploma.ibKoulutuksenOpiskeluoikeus.copy(iboTunniste = Some(tunniste))

  "IBIS-tuonnin rajapinta" - {
    "on sallittu vain OPH-pääkäyttäjälle" in {
      postTiedosto("esikatselu", Some(tiedostoTunnisteella(tunniste)), MockUsers.kalle) {
        verifyResponseStatus(403, KoskiErrorCategory.forbidden("Sallittu vain OPH-pääkäyttäjälle"))
      }
    }

    "vaatii tiedoston" in {
      postTiedosto("esikatselu", None) {
        verifyResponseStatus(400, KoskiErrorCategory.badRequest("Tiedosto puuttuu"))
      }
    }

    "esikatselu palauttaa tuloksen tallentamatta diplomaa" in {
      val oppijaOid = luoOppijaIbKoulutuksella()

      postTiedosto("esikatselu", Some(tiedostoTunnisteella(tunniste))) {
        verifyResponseStatusOk()
        val tulos = JsonSerializer.parse[IbisTuonninTulos](body)
        tulos.tallennettu should be(false)
        tulos.rivit.map(rivi => (rivi.iboTunniste, rivi.tila, rivi.oppijaOid, rivi.virheet)) should be(
          List((tunniste, IbisTuonninRivinTila.Uusi, Some(oppijaOid), Nil))
        )
      }
      ibDiplomat(oppijaOid) should be(empty)
    }

    "tuonti tallentaa uuden diploman" in {
      val oppijaOid = luoOppijaIbKoulutuksella()

      postTiedosto("tuonti", Some(tiedostoTunnisteella(tunniste))) {
        verifyResponseStatusOk()
        val tulos = JsonSerializer.parse[IbisTuonninTulos](body)
        tulos.tallennettu should be(true)
        tulos.rivit.map(rivi => (rivi.tila, rivi.virheet)) should be(List((IbisTuonninRivinTila.Uusi, Nil)))
        ibDiplomat(oppijaOid).flatMap(_.oid) should be(tulos.rivit.flatMap(_.diplomanOid))
      }
    }

    "tuonti kirjaa tiedonsiirtolokiin tallennetun rivin ja oppijaan yhdistämättömän rivin" in {
      val oppijaOid = luoOppijaIbKoulutuksella()
      val ennen = iboTiedonsiirrot()

      postTiedosto("tuonti", Some(tiedostoTunnisteella(tunniste) + tiedostoTunnisteella("tuntematon1") + "rikkinäinen rivi\n")) {
        verifyResponseStatusOk()
      }

      // Jäsentymätöntä riviä ei kirjata.
      val (tallennetut, hylätyt) = iboTiedonsiirrot().filterNot(ennen.contains).partition(_.oppija.flatMap(_.oid).contains(oppijaOid))
      tallennetut.map(rivi => (rivi.virhe, rivi.oppilaitos.map(_.oid))) should be(List((Nil, List(IBO.oid))))
      tallennetut.flatMap(_.suoritustiedot.map(_.koulutusmoduuli.nimi.map(_.get("fi")))) should be(List(Some("IB Diploma (IBO)")))
      hylätyt.map(rivi => (rivi.oppija.map(o => (o.kutsumanimi, o.sukunimi)), rivi.virhe.map(_.key), rivi.oppilaitos.map(_.oid), rivi.inputData)) should be(List((
        Some((Some("Dani"), Some("IB-Diploma"))),
        List("notFound.oppijaaEiLöydy"),
        List(IBO.oid),
        Some(JObject(
          "henkilö" -> JObject("etunimet" -> JString("Dani"), "kutsumanimi" -> JString("Dani"), "sukunimi" -> JString("IB-Diploma")),
          "iboTunniste" -> JString("tuntematon1"),
        )),
      )))
      iboTiedonsiirrot("api/tiedonsiirrot/virheet").map(_.id) should contain(hylätyt.head.id)
    }

    "tuonti kirjaa oppijalle rivin, jota ei voi muuntaa diplomaksi" in {
      val oppijaOid = luoOppijaIbKoulutuksella()
      val ennen = iboTiedonsiirrot()
      // BIOLOGY -> ART HISTORY, jolle ei ole vastinetta Koskessa.
      val tuntematonOppiaine = tiedostoTunnisteella(tunniste).replace("\"100088\"", "\"100058\"")

      postTiedosto("tuonti", Some(tuntematonOppiaine)) {
        verifyResponseStatusOk()
      }

      iboTiedonsiirrot().filterNot(ennen.contains).map(rivi => (rivi.oppija.flatMap(_.oid), rivi.virhe.map(_.key), rivi.inputData)) should be(List((
        Some(oppijaOid),
        List("badRequest"),
        Some(JObject("henkilö" -> JObject("oid" -> JString(oppijaOid)), "iboTunniste" -> JString(tunniste))),
      )))
    }

    "puuttuva LAST CHANGE DATE näkyy esikatselussa ja tiedonsiirtolokissa" in {
      val oppijaOid = luoOppijaIbKoulutuksella()
      val ennen = iboTiedonsiirrot()
      val ilmanPäivää = tiedostoTunnisteella(tunniste).replace("\"06/07/2016\"", "\"\"")

      postTiedosto("esikatselu", Some(ilmanPäivää)) {
        verifyResponseStatusOk()
        JsonSerializer.parse[IbisTuonninTulos](body).rivit.map(rivi => (rivi.tila, rivi.virheet)) should be(
          List((IbisTuonninRivinTila.Hylätty, List("LAST CHANGE DATE puuttuu")))
        )
      }
      postTiedosto("tuonti", Some(ilmanPäivää)) {
        verifyResponseStatusOk()
      }

      iboTiedonsiirrot().filterNot(ennen.contains).map(rivi => (rivi.oppija.flatMap(_.oid), rivi.virhe.map(_.message))) should be(List((
        Some(oppijaOid),
        List(JString("LAST CHANGE DATE puuttuu")),
      )))
    }

    "tuonti ei kirjaa tiedonsiirtolokiin rivejä, joita ei tuoda" in {
      luoOppijaIbKoulutuksella()
      val ennen = iboTiedonsiirrot()
      val hylättyTulos = tiedostoTunnisteella(tunniste).replace("\"37\",\"D\"", "\"37\",\"F\"")
      val kurssi = tiedostoTunnisteella("tuntematon3").replace("\"DIPLOMA\"", "\"COURSE\"")

      postTiedosto("tuonti", Some(hylättyTulos + kurssi)) {
        verifyResponseStatusOk()
        JsonSerializer.parse[IbisTuonninTulos](body).rivit.map(rivi => (rivi.tila, rivi.virheet)) should be(List(
          (IbisTuonninRivinTila.Hylätty, List("Tuloskoodia 'F' ei tuoda Koskeen")),
          (IbisTuonninRivinTila.Hylätty, List("CATEGORY-arvoa COURSE ei tuoda Koskeen")),
        ))
      }

      iboTiedonsiirrot() should be(ennen)
    }

    "esikatselu ei kirjaa tiedonsiirtolokiin" in {
      luoOppijaIbKoulutuksella()
      val ennen = iboTiedonsiirrot()

      postTiedosto("esikatselu", Some(tiedostoTunnisteella(tunniste) + tiedostoTunnisteella("tuntematon2"))) {
        verifyResponseStatusOk()
      }

      iboTiedonsiirrot() should be(ennen)
    }
  }

  private def iboTiedonsiirrot(polku: String = "api/tiedonsiirrot"): List[TiedonsiirtoRivi] = {
    KoskiApplicationForTests.tiedonsiirtoService.syncToOpenSearch(refresh = true)
    authGet(s"$polku?oppilaitos=${IBO.oid}", MockUsers.paakayttaja) {
      verifyResponseStatusOk()
      readPaginatedResponse[Tiedonsiirrot].henkilöt.flatMap(_.rivit)
    }
  }

  private def luoOppijaIbKoulutuksella(): String =
    setupOppijaWithOpiskeluoikeus(ibKoulutus, henkilö = KoskiSpecificMockOppijat.tyhjä) {
      verifyResponseStatusOk()
      readPutOppijaResponse.henkilö.oid
    }

  private def ibDiplomat(oppijaOid: String): Seq[IBDiplomaOpiskeluoikeus] =
    getOpiskeluoikeudet(oppijaOid).collect { case diploma: IBDiplomaOpiskeluoikeus => diploma }

  // Esimerkkitiedoston ensimmäinen rivi on myönnetty diploma.
  private def tiedostoTunnisteella(iboTunniste: String): String =
    Source.fromInputStream(getClass.getResourceAsStream("/ibis/esimerkki.csv"), "UTF-8").getLines().next()
      .replace("\"abc123\"", s"\"$iboTunniste\"") + "\n"

  private def postTiedosto[A](polku: String, sisältö: Option[String], käyttäjä: UserWithPassword = MockUsers.paakayttaja)(f: => A): A =
    post(
      s"api/ibis/$polku",
      params = Seq.empty,
      files = sisältö.map(s => "tiedosto" -> tiedostoksi(s)).toSeq,
      headers = authHeaders(käyttäjä),
    )(f)

  private def tiedostoksi(sisältö: String): File = {
    val tiedosto = File.createTempFile("ibis", ".csv")
    tiedosto.deleteOnExit()
    Files.write(tiedosto.toPath, sisältö.getBytes(StandardCharsets.UTF_8))
    tiedosto
  }
}
