package fi.oph.koski.opiskeluoikeus

import fi.oph.koski.api.misc.PutOpiskeluoikeusTestMethods
import fi.oph.koski.db.KoskiTables.KoskiOpiskeluOikeudet
import fi.oph.koski.db.PostgresDriverWithJsonSupport.api._
import fi.oph.koski.documentation.ExamplesIB
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.http.KoskiErrorCategory
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.koskiuser.{AccessType, KoskiSpecificSession, MockUsers, UserWithPassword}
import fi.oph.koski.log.AuditLogTester
import fi.oph.koski.schema._
import fi.oph.koski.{DatabaseTestMethods, KoskiApplicationForTests, KoskiHttpSpec}
import org.json4s.JsonAST.{JArray, JString, JValue}
import org.scalatest.freespec.AnyFreeSpec

import java.time.LocalDate

class KoodistonimienPaivitysSpec extends AnyFreeSpec with KoskiHttpSpec with PutOpiskeluoikeusTestMethods[IBOpiskeluoikeus] with DatabaseTestMethods {
  override def tag = implicitly[reflect.runtime.universe.TypeTag[IBOpiskeluoikeus]]
  override def defaultOpiskeluoikeus: IBOpiskeluoikeus = ExamplesIB.opiskeluoikeus

  private implicit lazy val pääkäyttäjä: KoskiSpecificSession =
    MockUsers.paakayttaja.toKoskiSpecificSession(KoskiApplicationForTests.käyttöoikeusRepository)

  private val oppijaOid = KoskiSpecificMockOppijat.eero.oid
  private val vanhaNimi = Some(Finnish("Vanha nimi"))
  private val ibKoodit = List(
    KoodistonimienPäivityksenKoodi("opiskeluoikeudentyyppi", "ibtutkinto"),
    KoodistonimienPäivityksenKoodi("suorituksentyyppi", "ibtutkinto"),
  )
  private lazy val uudetNimet = (
    KoskiApplicationForTests.koodistoViitePalvelu.validateRequired("opiskeluoikeudentyyppi", "ibtutkinto").nimi,
    List(KoskiApplicationForTests.koodistoViitePalvelu.validateRequired("suorituksentyyppi", "ibtutkinto").nimi),
  )

  "Koodistonimien päivitys" - {
    "on sallittu vain OPH-pääkäyttäjälle" in {
      päivitä(dryRun = true, user = MockUsers.kalle) {
        verifyResponseStatus(403, KoskiErrorCategory.forbidden("Sallittu vain OPH-pääkäyttäjälle"))
      }
    }

    "hylkää tuntemattoman tai tukemattoman koulutusmuodon ja tuntemattoman koodin" in {
      päivitä(dryRun = true, koulutusmuoto = "tuntematon") {
        verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.koodisto.tuntematonKoodi("Tuntematon koulutusmuoto: tuntematon"))
      }
      päivitä(dryRun = true, koulutusmuoto = "ylioppilastutkinto") {
        verifyResponseStatus(400, KoskiErrorCategory.badRequest("Koulutusmuotoa ylioppilastutkinto ei tueta, koska sen opiskeluoikeuksia ei tallenneta opiskeluoikeustauluun"))
      }
      päivitä(dryRun = true, koodit = List(KoodistonimienPäivityksenKoodi("suorituksentyyppi", "tuntematon"))) {
        verifyResponseStatus(400, KoskiErrorCategory.badRequest.validation.koodisto.tuntematonKoodi("Koodia ei löydy koodistosta: suorituksentyyppi/tuntematon"))
      }
    }

    "dry run raportoi päivitettävän opiskeluoikeuden tallentamatta sitä" in {
      val vanha = tallennaVanhoillaNimillä()

      val tulos = päivitäOk(dryRun = true)

      tulos.päivitettävät should contain(vanha.oid.get)
      tulos.muitaMuutoksia.map(_.opiskeluoikeusOid) should not contain(vanha.oid.get)
      tulos.virheet.map(_.opiskeluoikeusOid) should not contain(vanha.oid.get)
      lue(vanha.oid.get) should be(vanha)
    }

    "päivittää nimet ja kirjaa muutoksen pääkäyttäjälle versiohistoriaan ja audit-lokiin" in {
      val vanha = tallennaVanhoillaNimillä()
      AuditLogTester.clearMessages()

      val tulos = päivitäOk(dryRun = false)

      tulos.päivitettävät should contain(vanha.oid.get)
      tulos.virheet.map(_.opiskeluoikeusOid) should not contain(vanha.oid.get)
      val päivitetty = lue(vanha.oid.get)
      nimet(päivitetty) should be(uudetNimet)
      päivitetty.versionumero should be(vanha.versionumero.map(_ + 1))

      val muutos = KoskiApplicationForTests.historyRepository.findByOpiskeluoikeusOid(vanha.oid.get).get.last
      muutos.kayttajaOid should be(MockUsers.paakayttaja.oid)
      muutetutPolut(muutos.muutos) should not be empty
      all(muutetutPolut(muutos.muutos)) should (startWith("/tyyppi/nimi") or startWith("/suoritukset/1/tyyppi/nimi"))

      AuditLogTester.verifyLastAuditLogMessageForOperation(Map(
        "operation" -> "OPISKELUOIKEUS_MUUTOS",
        "user" -> Map("oid" -> MockUsers.paakayttaja.oid),
        "target" -> Map("oppijaHenkiloOid" -> oppijaOid, "opiskeluoikeusVersio" -> päivitetty.versionumero.get.toString),
      ))
    }

    "ei tallenna uutta versiota, kun nimet ovat jo ajan tasalla" in {
      val vanha = tallennaVanhoillaNimillä()
      päivitäOk(dryRun = false)
      val versio = lue(vanha.oid.get).versionumero

      päivitäOk(dryRun = false).päivitettävät should not contain(vanha.oid.get)
      lue(vanha.oid.get).versionumero should be(versio)
    }

    "päivittää myös opiskeluoikeuden, jonka validaatio hylkää" in {
      val vanha = tallennaVanhoillaNimillä(_.copy(arvioituPäättymispäivä = Some(LocalDate.of(2012, 8, 31))))
      validaatiovirheet(vanha) should contain(KoskiErrorCategory.badRequest.validation.date.arvioituPäättymisPäiväEnnenAlkamispäivää.key)

      päivitäOk(dryRun = false).virheet.map(_.opiskeluoikeusOid) should not contain(vanha.oid.get)

      nimet(lue(vanha.oid.get)) should be(uudetNimet)
    }

    "ei tallenna opiskeluoikeutta, jonka tallennus muuttaisi myös muita tietoja" in {
      val oid = tallennaVanhoillaNimillä().oid.get
      // Alkamispäivä lasketaan tallennuksessa tilasta, joten tallennus korjaisi vanhentuneen arvon.
      muokkaaTallennettuaDataa(oid)(_.replace(List("alkamispäivä"), JString("2000-01-01")))
      val data = tallennettuData(oid)

      val tulos = päivitäOk(dryRun = false)

      tulos.päivitettävät should not contain(oid)
      tulos.muitaMuutoksia should contain(KoodistonimienPäivityksenMuutMuutokset(oid, List("replace /alkamispäivä")))
      tulos.virheet should contain(KoodistonimienPäivityksenVirhe(oid, "Tallennus muuttaisi myös muita tietoja kuin koodiviitteitä"))
      tallennettuData(oid) should be(data)
    }

    "ohittaa mitätöidyn opiskeluoikeuden" in {
      val vanha = tallennaVanhoillaNimillä()
      delete(s"api/opiskeluoikeus/${vanha.oid.get}", headers = authHeaders(MockUsers.paakayttaja))(verifyResponseStatusOk())

      päivitäOk(dryRun = true).päivitettävät should not contain(vanha.oid.get)
    }
  }

  private def päivitä[A](
    dryRun: Boolean,
    koulutusmuoto: String = "ibtutkinto",
    koodit: List[KoodistonimienPäivityksenKoodi] = ibKoodit,
    user: UserWithPassword = MockUsers.paakayttaja,
  )(f: => A): A =
    post(
      "api/opiskeluoikeus/koodistonimet/",
      JsonSerializer.writeWithRoot(KoodistonimienPäivitysPyyntö(koulutusmuoto, koodit, dryRun)),
      headers = authHeaders(user) ++ jsonContent
    )(f)

  private def päivitäOk(dryRun: Boolean): KoodistonimienPäivityksenTulos =
    päivitä(dryRun) {
      verifyResponseStatusOk()
      JsonSerializer.parse[KoodistonimienPäivityksenTulos](body)
    }

  // Facade ei hae nimiä koodistosta, joten vanha nimi jää tallennettuun dataan kuten ennen koodiston muutosta.
  private def tallennaVanhoillaNimillä(muokkaa: IBOpiskeluoikeus => IBOpiskeluoikeus = identity): IBOpiskeluoikeus = {
    val opiskeluoikeusOid = setupOppijaWithOpiskeluoikeus(ExamplesIB.opiskeluoikeus) {
      verifyResponseStatusOk()
      readPutOppijaResponse.opiskeluoikeudet.head.oid
    }
    val tallennettu = lue(opiskeluoikeusOid)
    val vanhoillaNimillä = tallennettu.copy(
      tyyppi = tallennettu.tyyppi.copy(nimi = vanhaNimi),
      suoritukset = tallennettu.suoritukset.map {
        case s: IBTutkinnonSuoritus => s.copy(tyyppi = s.tyyppi.copy(nimi = vanhaNimi))
        case s => s
      }
    )
    KoskiApplicationForTests.oppijaFacade.createOrUpdate(
      Oppija(OidHenkilö(oppijaOid), List(muokkaa(vanhoillaNimillä))),
      allowUpdate = true,
      skipGlobaaliValidation = true,
      skipValidations = true,
    ).isRight should be(true)

    val vanha = lue(opiskeluoikeusOid)
    nimet(vanha) should be((vanhaNimi, List(vanhaNimi)))
    vanha
  }

  private def lue(opiskeluoikeusOid: String): IBOpiskeluoikeus =
    KoskiApplicationForTests.opiskeluoikeusRepository.findByOid(opiskeluoikeusOid).map(_.toOpiskeluoikeusUnsafe) match {
      case Right(oo: IBOpiskeluoikeus) => oo
      case muu => fail(s"IB-opiskeluoikeutta $opiskeluoikeusOid ei löytynyt: $muu")
    }

  private def tallennettuData(opiskeluoikeusOid: String): JValue =
    runDbSync(KoskiOpiskeluOikeudet.filter(_.oid === opiskeluoikeusOid).map(_.data).result.head)

  // Ohittaa versiohistorian, joten muokattu opiskeluoikeus ei saa tallentua testissä uudelleen:
  // historiatarkistus kirjaisi virheen, jonka OpiskeluoikeusHistorySpec laskee.
  private def muokkaaTallennettuaDataa(opiskeluoikeusOid: String)(muokkaa: JValue => JValue): Unit =
    runDbSync(KoskiOpiskeluOikeudet.filter(_.oid === opiskeluoikeusOid).map(_.data).update(muokkaa(tallennettuData(opiskeluoikeusOid))))

  private def nimet(oo: IBOpiskeluoikeus): (Option[LocalizedString], List[Option[LocalizedString]]) =
    (oo.tyyppi.nimi, oo.suoritukset.collect { case s: IBTutkinnonSuoritus => s.tyyppi.nimi })

  private def muutetutPolut(muutos: JValue): List[String] = muutos match {
    case JArray(operaatiot) => operaatiot.map(op => (op \ "path").values.toString)
    case _ => Nil
  }

  private def validaatiovirheet(oo: IBOpiskeluoikeus): List[String] =
    KoskiApplicationForTests.validator
      .extractUpdateFieldsAndValidateOpiskeluoikeus(JsonSerializer.serializeWithRoot(oo))(pääkäyttäjä, AccessType.write)
      .left.toOption.toList
      .flatMap(_.errors.map(_.key))
}
