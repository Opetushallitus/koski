package fi.oph.koski.opiskeluoikeus

import fi.oph.koski.api.misc.OpiskeluoikeusTestMethodsAmmatillinen
import fi.oph.koski.db.PostgresDriverWithJsonSupport.plainAPI._
import fi.oph.koski.db.SQLHelpers.concatMany
import fi.oph.koski.db.{KoskiOpiskeluoikeusRow, QueryMethods}
import fi.oph.koski.documentation.AmmatillinenExampleData._
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.json.JsonDiff.jsonDiff
import fi.oph.koski.log.AuditLogTester
import fi.oph.koski.raportointikanta.RaportointikantaTestMethods
import fi.oph.koski.schema._
import fi.oph.koski.{DirtiesFixtures, KoskiApplicationForTests, KoskiHttpSpec}
import org.json4s.JsonAST.JString
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers
import slick.jdbc.SQLActionBuilder

class LinkitettyjenPerusteidenNimienKorjausSpec
  extends AnyFreeSpec
    with Matchers
    with KoskiHttpSpec
    with OpiskeluoikeusTestMethodsAmmatillinen
    with RaportointikantaTestMethods
    with DirtiesFixtures {

  import LinkitettyjenPerusteidenNimienKorjaus.Tulos._

  private val diaarinumero = "OPH-2762-2017"
  private lazy val korjaus = new LinkitettyjenPerusteidenNimienKorjaus(KoskiApplicationForTests, tallennustenVäliMs = 0)

  private var korjattavaOid: String = _
  private var listaltaPuuttuvaOid: String = _
  private var muutakinMuuttavaOid: String = _

  override protected def alterFixture(): Unit = {
    korjattavaOid = luoOpiskeluoikeusIlmanPerusteenNimeä(KoskiSpecificMockOppijat.eero)
    listaltaPuuttuvaOid = luoOpiskeluoikeusIlmanPerusteenNimeä(KoskiSpecificMockOppijat.markkanen)
    muutaData(listaltaPuuttuvaOid, sql"""jsonb_set(data, '{suoritukset,0,osasuoritukset,0,tutkinto,tunniste,koodiarvo}', '"331101"')""")
    muutakinMuuttavaOid = luoOpiskeluoikeusIlmanPerusteenNimeä(KoskiSpecificMockOppijat.teija)
    muutaData(muutakinMuuttavaOid, sql"""data - 'ostettu'""")
    reloadRaportointikanta()
  }

  "Linkitettyjen tutkinnon osien perusteiden nimien korjaus" - {
    "Dry run laskee korjattavat, mutta ei tallenna mitään" in {
      val ennen = kaikkiRivit
      AuditLogTester.clearMessages()

      korjaus.run(dryRun = true)(diaarinumero) should equal(Map(Korjattava -> 1, MuuttaisiMuutakin -> 1))

      kaikkiRivit should equal(ennen)
      AuditLogTester.verifyNoAuditLogMessagesForOperation("OPISKELUOIKEUS_MUUTOS")
    }

    "Tallennus vaihtaa vain linkitetyn perusteen nimen ja kirjoittaa auditlokin" in {
      val ennen = rivi(korjattavaOid)
      val muutEnnen = List(listaltaPuuttuvaOid, muutakinMuuttavaOid).map(rivi)
      AuditLogTester.clearMessages()

      korjaus.run(dryRun = false)(diaarinumero) should equal(Map(Korjattu -> 1, MuuttaisiMuutakin -> 1))

      val jälkeen = rivi(korjattavaOid)
      jälkeen.versionumero should equal(ennen.versionumero + 1)
      perusteenNimi(jälkeen) should equal(JString("Autoalan perustutkinto"))
      jsonDiff(ennen.data, jälkeen.data).arr.map(_ \ "path") should equal(List(JString("/suoritukset/0/osasuoritukset/0/tutkinto/perusteenNimi")))
      AuditLogTester.verifyLastAuditLogMessageForOperation(Map(
        "operation" -> "OPISKELUOIKEUS_MUUTOS",
        "target" -> Map("opiskeluoikeusId" -> ennen.id.toString, "opiskeluoikeusVersio" -> jälkeen.versionumero.toString)
      ))

      List(listaltaPuuttuvaOid, muutakinMuuttavaOid).map(rivi) should equal(muutEnnen)
    }

    "Uusi ajo ei tallenna jo korjattua uudestaan" in {
      val ennen = rivi(korjattavaOid)
      korjaus.run(dryRun = false)(diaarinumero) should equal(Map(EiMuutettavaa -> 1, MuuttaisiMuutakin -> 1))
      rivi(korjattavaOid) should equal(ennen)
    }
  }

  // Vastaa ennen TOR-2870:aa tallennettua dataa
  private def luoOpiskeluoikeusIlmanPerusteenNimeä(oppija: Henkilö): String = {
    val linkitettyTutkinto = AmmatillinenTutkintoKoulutus(Koodistokoodiviite("351301", "koulutus"), Some(diaarinumero))
    val oid = setupOppijaWithAndGetOpiskeluoikeus(
      makeOpiskeluoikeus().copy(suoritukset = List(autoalanPerustutkinnonSuoritus().copy(
        suoritustapa = Koodistokoodiviite("ops", "ammatillisentutkinnonsuoritustapa"),
        osasuoritukset = Some(List(MuunAmmatillisenTutkinnonOsanSuoritus(
          koulutusmoduuli = MuuValtakunnallinenTutkinnonOsa(Koodistokoodiviite("100023", "tutkinnonosat"), true, Some(LaajuusOsaamispisteissä(30))),
          tutkinto = Some(linkitettyTutkinto),
          toimipiste = Some(stadinToimipiste),
          arviointi = Some(List(arviointiKiitettävä)),
          tutkinnonOsanRyhmä = ammatillisetTutkinnonOsat
        )))
      ))),
      oppija
    ).oid.get
    muutaData(oid, sql"""data #- '{suoritukset,0,osasuoritukset,0,tutkinto,perusteenNimi}'""")
    oid
  }

  private def muutaData(oid: String, uusiData: SQLActionBuilder): Unit = {
    val muutettuja = QueryMethods.runDbSync(
      KoskiApplicationForTests.masterDatabase.db,
      concatMany(Some(sql"update opiskeluoikeus set data = "), Some(uusiData), Some(sql" where oid = $oid")).asUpdate
    )
    muutettuja should equal(1)
  }

  private def rivi(oid: String): KoskiOpiskeluoikeusRow =
    KoskiApplicationForTests.possu.findByOidIlmanKäyttöoikeustarkistusta(oid).getOrElse(fail(s"Opiskeluoikeutta $oid ei löydy"))

  private def kaikkiRivit = List(korjattavaOid, listaltaPuuttuvaOid, muutakinMuuttavaOid).map(rivi)

  private def linkitettyTutkinto(row: KoskiOpiskeluoikeusRow) =
    ((row.data \ "suoritukset")(0) \ "osasuoritukset")(0) \ "tutkinto"

  private def perusteenNimi(row: KoskiOpiskeluoikeusRow) = linkitettyTutkinto(row) \ "perusteenNimi" \ "fi"
}
