package fi.oph.koski.massaluovutus.sisaltyvatopiskeluoikeudet

import fi.oph.koski.config.{Environment, KoskiApplication}
import fi.oph.koski.db.PostgresDriverWithJsonSupport.plainAPI._
import fi.oph.koski.koskiuser.{KoskiSpecificSession, Session}
import fi.oph.koski.log.AuditLogMessage.AuditLogMessageField
import fi.oph.koski.log.{KoskiAuditLogMessageField, KoskiOperation, OpiskeluoikeusOiditAuditLog}
import fi.oph.koski.massaluovutus.MassaluovutusUtils.auditlokinKentät
import fi.oph.koski.massaluovutus.organisaationopiskeluoikeudet.{MassaluovutusQueryOrganisaationOpiskeluoikeudetBase, QueryOrganisaationOpiskeluoikeudetCsvDocumentation}
import fi.oph.koski.massaluovutus.{PartitionSupport, QueryFormat, QueryResultWriter}
import fi.oph.koski.organisaatio.{MockOrganisaatiot, OrganisaationAlaisetOrganisaatiot}
import fi.oph.koski.schema.Organisaatio
import fi.oph.koski.schema.Organisaatio.Oid
import fi.oph.koski.schema.annotation.EnumValues
import fi.oph.scalaschema.annotation.{Description, Title}
import slick.jdbc.SQLActionBuilder

import java.time.{LocalDate, LocalDateTime}

@Title("Organisaation opiskeluoikeuksiin sisältyvät opiskeluoikeudet")
@Description("Palauttaa muiden oppilaitosten opiskeluoikeudet, jotka on merkitty sisältyviksi (kenttä sisältyyOpiskeluoikeuteen) organisaation tai sen alaorganisaatioiden opiskeluoikeuksiin. Täydentää organisaationOpiskeluoikeudet-kyselyä: sisältyvyys on merkitty vain sisältyvään opiskeluoikeuteen, joten sisältävän opiskeluoikeuden oppilaitos ei muuten näe, mitkä muualle kirjatut opiskeluoikeudet on liitetty sen omiin opiskeluoikeuksiin.")
@Description("Hakuehdot kohdistuvat palautettaviin eli sisältyviin opiskeluoikeuksiin, eivät organisaation omiin sisältäviin opiskeluoikeuksiin. Opiskeluoikeus palautetaan vain, jos sen sisältävä opiskeluoikeus on olemassa eikä sitä ole mitätöity. Kunkin palautetun opiskeluoikeuden kenttä sisältyyOpiskeluoikeuteen kertoo, mihin organisaation opiskeluoikeuteen se on liitetty. Jos sisältyvyys poistetaan, sisältyvä opiskeluoikeus liitetään toiseen opiskeluoikeuteen tai sisältävä opiskeluoikeus mitätöidään, opiskeluoikeus jää pois kyselyn tuloksista. Poistumisesta ei tule erillistä tietoa, eikä se näy muuttunutJälkeen-ehdolla haettaessa.")
@Description("Kysely on käytettävissä samoilla käyttöoikeuksilla kuin organisaationOpiskeluoikeudet: käyttäjällä on oltava lukuoikeus kyselyn organisaatioon sekä luottamuksellisten tietojen lukuoikeus samaan organisaatioon. Palautettavat koulutusmuodot rajautuvat käyttäjän koulutusmuotokohtaisiin käyttöoikeuksiin.")
trait MassaluovutusQuerySisaltyvatOpiskeluoikeudet extends MassaluovutusQueryOrganisaationOpiskeluoikeudetBase {
  @EnumValues(Set("sisaltyvatOpiskeluoikeudet"))
  def `type`: String

  def withOrganisaatioOid(organisaatioOid: Oid): MassaluovutusQuerySisaltyvatOpiskeluoikeudet

  // Suljettu tuotannossa, kunnes kysely otetaan käyttöön
  override def queryAllowed(application: KoskiApplication)(implicit user: Session): Boolean =
    !Environment.isProdEnvironment(application.config) && super.queryAllowed(application)

  // Sisältävän opiskeluoikeuden oppilaitoksella on lukuoikeus sisältyvään opiskeluoikeuteen saman sarakkeen
  // perusteella (ks. KoskiTables.KoskiOpiskeluOikeudetWithAccessCheck). Ostopalveluyksiköitä ei huomioida,
  // koska lukuoikeuskaan ei ulotu niiden kautta sisältyviin opiskeluoikeuksiin.
  protected def organisaatioFilter(organisaatiot: OrganisaationAlaisetOrganisaatiot): SQLActionBuilder =
    sql"""
      AND sisaltava_opiskeluoikeus_oppilaitos_oid = ANY(${organisaatiot.hierarkia})
      AND EXISTS (
        SELECT 1 FROM opiskeluoikeus sisaltava
        WHERE sisaltava.oid = opiskeluoikeus.sisaltava_opiskeluoikeus_oid
          AND NOT sisaltava.poistettu
          AND NOT sisaltava.mitatoity
      )
    """

  // Toisen oppilaitoksen opiskeluoikeudet kirjataan oppijakohtaisesti, jotta luovutus näkyy oppijalle Oma Opintopolussa
  override protected def auditLogKysely(queryId: String)(implicit user: Session): Unit = ()

  override protected def auditLogOppija(oppijaOid: String, opiskeluoikeusOidit: Seq[String], queryId: String, tiedosto: Option[String])(implicit user: KoskiSpecificSession): Unit =
    OpiskeluoikeusOiditAuditLog.log(
      KoskiOperation.SISALTYVAT_OPISKELUOIKEUDET_KATSOMINEN,
      oppijaOid,
      opiskeluoikeusOidit,
      auditlokinKentät(queryId, tiedosto) ++ Map[AuditLogMessageField, String](
        KoskiAuditLogMessageField.juuriOrganisaatio -> organisaatioOid.get,
        KoskiAuditLogMessageField.hakuEhto -> hakuehdotAuditLokiin,
      ),
    )
}

@Title("(JSON)")
@Description("Tulostiedostot vastaavat organisaationOpiskeluoikeudet-kyselyn json-muotoa: yksi tiedosto oppijaa kohden. Vastauksen skeema on saatavana <a href=\"/koski/json-schema-viewer/?schema=massaluovutus-oppija-result.json\">täältä.</a>")
case class MassaluovutusQuerySisaltyvatOpiskeluoikeudetJson(
  `type`: String = "sisaltyvatOpiskeluoikeudet",
  @EnumValues(Set(QueryFormat.json))
  format: String = QueryFormat.json,
  organisaatioOid: Option[Organisaatio.Oid] = None,
  alkanutAikaisintaan: LocalDate,
  alkanutViimeistään: Option[LocalDate] = None,
  päättynytAikaisintaan: Option[LocalDate] = None,
  päättynytViimeistään: Option[LocalDate] = None,
  eiPäättymispäivää: Option[Boolean] = None,
  muuttunutJälkeen: Option[LocalDateTime] = None,
  koulutusmuoto: Option[String] = None,
  mitätöidyt: Option[Boolean] = None,
) extends MassaluovutusQuerySisaltyvatOpiskeluoikeudet {
  def withOrganisaatioOid(organisaatioOid: Oid): MassaluovutusQuerySisaltyvatOpiskeluoikeudetJson = copy(organisaatioOid = Some(organisaatioOid))

  def fetchData(
    application: KoskiApplication,
    writer: QueryResultWriter,
    organisaatiot: OrganisaationAlaisetOrganisaatiot,
  )(implicit user: KoskiSpecificSession): Either[String, Unit] =
    fetchDataAsJson(application, writer, organisaatiot)
}

@Title("(CSV)")
@Description("Tulostiedostot vastaavat organisaationOpiskeluoikeudet-kyselyn csv-muotoa: tiedostojen skeema vastaa KOSKI-raportointikannan skeemaa, ja id-kentät ovat kyselykohtaisia. Kenttä sisaltyy_opiskeluoikeuteen_oid kertoo, mihin organisaation opiskeluoikeuteen opiskeluoikeus on liitetty. Tiedostoa ei luoda, jos se jää sisällöltään tyhjäksi.")
@Description("Jos tulostiedosto on liian iso (n. 5 gigatavua), kysely epäonnistuu. Tee silloin kysely lyhyemmälle aikavälille tai käytä formaattia text/x-csv-partition, jolloin tiedostot jaetaan useampaan palaseen ja tiedostonimissä on mukana palasen numero. Otsikkorivi on vain ensimmäisessä palasessa, joten palaset voi yhdistää sellaisinaan peräkkäin.")
@Description(QueryOrganisaationOpiskeluoikeudetCsvDocumentation.fileDescriptionsAsHtml)
case class MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv(
  `type`: String = "sisaltyvatOpiskeluoikeudet",
  @EnumValues(Set(QueryFormat.csv, QueryFormat.csvPartition))
  format: String = QueryFormat.csv,
  organisaatioOid: Option[Organisaatio.Oid] = None,
  alkanutAikaisintaan: LocalDate,
  alkanutViimeistään: Option[LocalDate] = None,
  päättynytAikaisintaan: Option[LocalDate] = None,
  päättynytViimeistään: Option[LocalDate] = None,
  eiPäättymispäivää: Option[Boolean] = None,
  muuttunutJälkeen: Option[LocalDateTime] = None,
  koulutusmuoto: Option[String] = None,
  mitätöidyt: Option[Boolean] = None,
  @Description("Jos true, ei kyselyllä luoda osasuoritustiedostoja")
  eiOsasuorituksia: Option[Boolean] = None,
  @Description("Jos true, ei kyselyllä luoda opiskeluoikeuden aikajaksotiedostoja")
  eiAikajaksoja: Option[Boolean] = None,
) extends MassaluovutusQuerySisaltyvatOpiskeluoikeudet with PartitionSupport {
  def partitionFormats: Seq[String] = Seq(QueryFormat.csvPartition)

  def withOrganisaatioOid(organisaatioOid: Oid): MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv = copy(organisaatioOid = Some(organisaatioOid))

  def fetchData(
    application: KoskiApplication,
    writer: QueryResultWriter,
    organisaatiot: OrganisaationAlaisetOrganisaatiot,
  )(implicit user: KoskiSpecificSession): Either[String, Unit] =
    fetchDataAsCsv(
      application,
      writer,
      organisaatiot,
      partitioned = format == QueryFormat.csvPartition,
      includeAikajaksot = !eiAikajaksoja.contains(true),
      includeOsasuoritukset = !eiOsasuorituksia.contains(true),
    )
}

object MassaluovutusQuerySisaltyvatOpiskeluoikeudetDocumentation {
  def jsonExample: MassaluovutusQuerySisaltyvatOpiskeluoikeudetJson = MassaluovutusQuerySisaltyvatOpiskeluoikeudetJson(
    organisaatioOid = Some(MockOrganisaatiot.helsinginKaupunki),
    alkanutAikaisintaan = LocalDate.of(2024, 1, 1),
  )

  def csvExample: MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv = MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv(
    organisaatioOid = Some(MockOrganisaatiot.helsinginKaupunki),
    alkanutAikaisintaan = LocalDate.of(2024, 1, 1),
  )
}
