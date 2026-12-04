package fi.oph.koski.massaluovutus.organisaationopiskeluoikeudet

import fi.oph.koski.config.KoskiApplication
import fi.oph.koski.db.KoskiOpiskeluoikeusRowImplicits._
import fi.oph.koski.db.PostgresDriverWithJsonSupport.plainAPI._
import fi.oph.koski.db._
import fi.oph.koski.henkilo.LaajatOppijaHenkilöTiedot
import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.json.SensitiveDataAllowed
import fi.oph.koski.koskiuser.{AccessType, KoskiSpecificSession, OoPtsMask, Session}
import fi.oph.koski.log.KoskiAuditLogMessageField.hakuEhto
import fi.oph.koski.log.KoskiOperation.OPISKELUOIKEUS_HAKU
import fi.oph.koski.log.{AuditLog, KoskiAuditLogMessage, Logging}
import fi.oph.koski.massaluovutus.MassaluovutusUtils.{QueryResourceManager, auditlokinKentät, defaultOrganisaatio}
import fi.oph.koski.massaluovutus.{KoulutuksenjärjestäjienMassaluovutusQueryParameters, MassaluovutusUtils, QueryResultWriter}
import fi.oph.koski.opiskeluoikeus.OpiskeluoikeusQueryContext
import fi.oph.koski.organisaatio.OrganisaationAlaisetOrganisaatiot
import fi.oph.koski.raportointikanta.{LoadErrorResult, OpiskeluoikeusLoaderRowBuilder}
import fi.oph.koski.schema.annotation.EnumValues
import fi.oph.koski.schema.Organisaatio
import fi.oph.koski.util.Retry.retryWithInterval
import fi.oph.scalaschema.annotation.Description
import slick.jdbc.SQLActionBuilder

import java.sql.Timestamp
import java.time.format.DateTimeFormatter
import java.time.{LocalDate, LocalDateTime}
import scala.collection.mutable
import scala.concurrent.duration.DurationInt
import scala.util.Using

// Hakuehdot, käyttöoikeustarkistus ja tulosten haku kyselyille, jotka palauttavat opiskeluoikeuksia
// organisaatiorajauksella. Toteuttava kysely määrittelee, miten opiskeluoikeus kuuluu organisaation piiriin.
trait MassaluovutusQueryOrganisaationOpiskeluoikeudetBase extends KoulutuksenjärjestäjienMassaluovutusQueryParameters with DatabaseConverters with Logging {
  @Description("Kyselyyn otettavan koulutustoimijan tai oppilaitoksen oid. Jos ei ole annettu, päätellään käyttäjän käyttöoikeuksista.")
  def organisaatioOid: Option[String]
  @Description("Palauta vain opiskeluoikeudet, jotka ovat alkaneet annettuna päivänä tai myöhemmin.")
  def alkanutAikaisintaan: LocalDate
  @Description("Palauta vain opiskeluoikeudet, jotka ovat alkaneet annettuna päivänä tai aiemmin.")
  def alkanutViimeistään: Option[LocalDate]

  @Description("Palauta vain opiskeluoikeudet, jotka ovat päättyneet annettuna päivänä tai myöhemmin.")
  def päättynytAikaisintaan: Option[LocalDate]

  @Description("Palauta vain opiskeluoikeudet, jotka ovat päättyneet annettuna päivänä tai aiemmin.")
  def päättynytViimeistään: Option[LocalDate]
  @Description("Jos true, haetaan vain opiskeluoikeudet, jotka eivät ole päättyneet tai merkitty päättymään tulevaisuudessa.")
  @Description("Ei voi olla asetettuna, jos päättynytAikaisintaan tai päättynytViimeistään on asetettu.")
  def eiPäättymispäivää: Option[Boolean]

  @Description("Palauta vain opiskeluoikeudet, joita on päivitetty annetun ajanhetken jälkeen.")
  @Description("Haettaessa muuttuneita opiskeluoikeuksia sitten viimeisen datahaun, kannattaa tätä arvoa aikaistaa tunnilla, jotta varmistaa kaikkien muutoksien osumisen tulosjoukkoon.")
  def muuttunutJälkeen: Option[LocalDateTime]
  @Description("Palauta vain opiskeluoikeudet, joilla on annettu koulutusmuoto.")
  @EnumValues(MassaluovutusQueryOrganisaationOpiskeluoikeudet.allowedKoulutusmuodot)
  def koulutusmuoto: Option[String]
  @Description("Jos true, palautetaan myös mitätöidyt opiskeluoikeudet")
  def mitätöidyt: Option[Boolean]

  def fetchData(application: KoskiApplication, writer: QueryResultWriter, organisaatiot: OrganisaationAlaisetOrganisaatiot)(implicit user: KoskiSpecificSession): Either[String, Unit]

  def withOrganisaatioOid(organisaatioOid: Organisaatio.Oid): MassaluovutusQueryOrganisaationOpiskeluoikeudetBase

  // Ehto, jolla opiskeluoikeus kuuluu kyselyn organisaation piiriin. Alkaa " AND ".
  protected def organisaatioFilter(organisaatiot: OrganisaationAlaisetOrganisaatiot): SQLActionBuilder

  def run(application: KoskiApplication, writer: QueryResultWriter)(implicit user: Session with SensitiveDataAllowed): Either[String, Unit] = withKoskiSpecificSession { implicit u =>
    val organisaatiot = application.organisaatioService.organisaationAlaisetOrganisaatiot(organisaatioOid.get)
    auditLogKysely(writer.queryId.toString)
    fetchData(
      application = application,
      writer = writer,
      organisaatiot = organisaatiot,
    )
  }

  def queryAllowed(application: KoskiApplication)(implicit user: Session): Boolean = withKoskiSpecificSession { u =>
    organisaatioOid.exists(oid =>
      u.hasLuottamuksellisetTiedot(oid) && (
        u.hasGlobalReadAccess || (
          u.organisationOids(AccessType.read).contains(oid)
            && koulutusmuoto.forall(k => u.allowedOpiskeluoikeudetJaPäätasonSuoritukset.intersects(OoPtsMask(k)))
        )
      )
    )
  }

  override def fillAndValidate(implicit user: Session): Either[HttpStatus, MassaluovutusQueryOrganisaationOpiskeluoikeudetBase] = {
    for {
      s1 <-
        if (organisaatioOid.isEmpty) {
          defaultOrganisaatio.map(withOrganisaatioOid)
        } else {
          Right(this)
        }
      s2 <-
        if (s1.eiPäättymispäivää.contains(true) && (s1.päättynytViimeistään.isDefined || s1.päättynytAikaisintaan.isDefined)) {
          Left(KoskiErrorCategory.badRequest("eiPäättymispäivää ei voi olla true, jos päättynytAikaisintaan tai päättynysViimeistään on annettu"))
        } else {
          Right(s1)
        }
    } yield s2
  }

  protected def auditLogKysely(queryId: String)(implicit user: Session): Unit =
    AuditLog.log(KoskiAuditLogMessage(
      OPISKELUOIKEUS_HAKU,
      user,
      auditlokinKentät(queryId) ++ Map(hakuEhto -> hakuehdotAuditLokiin),
    ))

  protected def auditLogOppija(oppijaOid: String, opiskeluoikeusOidit: Seq[String], queryId: String, tiedosto: Option[String])(implicit user: KoskiSpecificSession): Unit = ()

  protected def hakuehdotAuditLokiin: String =
    OpiskeluoikeusQueryContext.queryForAuditLog(Map(
      "organisaatio" -> List(organisaatioOid.get),
      "alkanutAikaisintaan" -> List(alkanutAikaisintaan.format(DateTimeFormatter.ISO_DATE)),
      "alkanutViimeistään" -> alkanutViimeistään.toList.map(_.format(DateTimeFormatter.ISO_DATE)),
      "päättynytAikaisintaan" -> päättynytAikaisintaan.toList.map(_.format(DateTimeFormatter.ISO_DATE)),
      "päättynytViimeistään" -> päättynytViimeistään.toList.map(_.format(DateTimeFormatter.ISO_DATE)),
      "eiPäättymispäivää" -> eiPäättymispäivää.toList.map(_.toString),
      "muuttunutJälkeen" -> muuttunutJälkeen.toList.map(_.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)),
      "koulutusmuoto" -> koulutusmuoto.toList,
      "mitätöidyt" -> mitätöidyt.toList.map(_.toString),
    ).filter(_._2.nonEmpty))

  protected def getDb(application: KoskiApplication): DB = application.replicaDatabase.db

  protected def defaultBaseFilter(organisaatiot: OrganisaationAlaisetOrganisaatiot)(implicit session: KoskiSpecificSession): SQLActionBuilder = SQLHelpers.concatMany(
    Some(sql"WHERE NOT poistettu "),
    if (includeMitätöidyt(session)) None else Some(sql" AND NOT mitatoity "),
    Some(organisaatioFilter(organisaatiot)),
    Some(sql" AND alkamispaiva >= $alkanutAikaisintaan "),
    alkanutViimeistään.map(l => sql" AND alkamispaiva <= $l "),
    päättynytAikaisintaan.map(l => sql" AND paattymispaiva >= $l"),
    päättynytViimeistään.map(l => sql" AND paattymispaiva <= $l"),
    eiPäättymispäivää.flatMap(b => if (b) Some(sql" AND paattymispaiva IS NULL ") else Some(sql" AND paattymispaiva IS NOT NULL ")),
    muuttunutJälkeen.map(Timestamp.valueOf).map(a => sql" AND aikaleima >= $a "),
    Some(koulutusmuotoFilter(session)),
  )

  // Koulutusmuotorajaus on tehtävä aina, myös käyttäjälle, jolla on oikeus kaikkiin allowedKoulutusmuodot-listan
  // muotoihin: muuten kyselyyn osuisivat listan ulkopuoliset tyypit (ahvenanmaanperusopetus, kielitutkinto,
  // ylioppilastutkinto).
  //
  // Päätason suoritukseen rajattu oikeus (esim. AMMATILLINENKOULUTUS__TELMA) rajaa vain oman koulutusmuotonsa
  // opiskeluoikeuksia. KoskiOpiskeluOikeudetWithAccessCheck rajaa suoritustyypit kaikista koulutusmuodoista kerralla.
  private def koulutusmuotoFilter(session: KoskiSpecificSession): SQLActionBuilder = {
    val maskit = session.allowedOpiskeluoikeudetJaPäätasonSuoritukset
      .filter(m => MassaluovutusQueryOrganisaationOpiskeluoikeudet.allowedKoulutusmuodot.contains(m.opiskeluoikeus))
      .filter(m => koulutusmuoto.forall(_ == m.opiskeluoikeus))
    val kokonaanSallitut = maskit.filter(_.päätasonSuoritukset.isEmpty).map(_.opiskeluoikeus)
    val päätasonSuorituksiinRajatut = maskit.toList
      .filterNot(m => kokonaanSallitut.contains(m.opiskeluoikeus))
      .map { m =>
        val suoritustyypit: List[String] = m.päätasonSuoritukset.getOrElse(Nil)
        sql" OR (koulutusmuoto = ${m.opiskeluoikeus} AND suoritustyypit && $suoritustyypit::text[]) "
      }
    val ehdot = List(sql" AND (koulutusmuoto = any(${kokonaanSallitut.toList})") ++ päätasonSuorituksiinRajatut ++ List(sql") ")
    ehdot.reduce(SQLHelpers.concat)
  }

  protected def getOppijaOids(db: DB, filters: SQLActionBuilder): Seq[String] = QueryMethods.runDbSync(
    db,
    SQLHelpers.concat(
      SQLHelpers.concat(sql"SELECT DISTINCT oppija_oid FROM opiskeluoikeus ", filters),
      sql"ORDER BY oppija_oid asc"
    ).as[(String)]
  )

  protected def forEachHenkilöAndOpiskeluoikeudet(
    application: KoskiApplication,
    filters: SQLActionBuilder,
    henkilöt: List[LaajatOppijaHenkilöTiedot])
    (f: (LaajatOppijaHenkilöTiedot, Seq[KoskiOpiskeluoikeusRow]) => Unit,
  ): Unit =
    henkilöt.foreach { henkilö =>
        val henkilöFilter = SQLHelpers.concat(filters, sql"AND oppija_oid = ANY(${henkilö.kaikkiOidit})")
        val opiskeluoikeudet = QueryMethods.runDbSync(
          getDb(application),
          SQLHelpers.concat(sql"SELECT * FROM opiskeluoikeus ", henkilöFilter).as[KoskiOpiskeluoikeusRow]
        )
        f(henkilö, opiskeluoikeudet)
      }


  protected def forEachOppijanOpiskeluoikeudet(
    application: KoskiApplication,
    filters: SQLActionBuilder,
    oppijaOids: Seq[String])(f: (String, Option[String], Seq[KoskiOpiskeluoikeusRow]) => Unit,
  ): Unit =
    oppijaOids.foreach { oid =>
      QueryMethods.runDbSync(application.henkilöCache.db, application.henkilöCache.getCachedAction(oid))
        .map { henkilö =>
          val masterOid = henkilö.henkilöRow.masterOid
          val oids = List(henkilö.henkilöRow.oid) ++
            masterOid.toList ++
            masterOid.map(application.henkilöCache.resolveLinkedOids).toList.flatten
          val henkilöFilter = SQLHelpers.concat(filters, sql"AND oppija_oid = ANY(${oids})")
          val opiskeluoikeudet = QueryMethods.runDbSync(
            getDb(application),
            SQLHelpers.concat(sql"SELECT * FROM opiskeluoikeus ", henkilöFilter).as[KoskiOpiskeluoikeusRow]
          )
          f(oid, masterOid, opiskeluoikeudet)
        }
    }

  // Raportointikannan muotoiset csv-tiedostot koko kyselylle, ei oppijakohtaisia tiedostoja
  protected def fetchDataAsCsv(
    application: KoskiApplication,
    writer: QueryResultWriter,
    organisaatiot: OrganisaationAlaisetOrganisaatiot,
    partitioned: Boolean,
    includeAikajaksot: Boolean,
    includeOsasuoritukset: Boolean,
  )(implicit user: KoskiSpecificSession): Either[String, Unit] = QueryResourceManager(logger) { mgr =>
    implicit val manager: Using.Manager = mgr

    val db = getDb(application)
    val filters = defaultBaseFilter(organisaatiot)
    val oppijaOids = getOppijaOids(db, filters)

    val partitionSize = if (partitioned) Some(QueryResultWriter.defaultPartitionSize(application.config)) else None
    val opiskeluoikeusCsv = CsvResultFile.opiskeluoikeudet.create(writer, partitionSize)
    val päätasonSuoritusCsv = CsvResultFile.päätasonSuoritukset.create(writer, partitionSize)
    val osasuoritusCsv = CsvResultFile.osasuoritukset.create(writer, partitionSize)
    val opiskeluoikeudenAikajaksoCsv = CsvResultFile.opiskeluoikeudenAikajaksot.create(writer, partitionSize)
    val esiopetuksenAikajaksoCsv = CsvResultFile.esiopetuksenOpiskeluoikeudenAikajaksot.create(writer, partitionSize)
    val mitätöityOpiskeluoikeusCsv = CsvResultFile.mitätöidytOpiskeluoikeudet.create(writer, partitionSize)

    // Slave-oidin haku palauttaa myös masterin ja muiden linkitettyjen oidien opiskeluoikeudet,
    // joten sama opiskeluoikeus tulisi muuten vastaan kerran kutakin tulosjoukossa olevaa oidia kohden
    val käsitellyt = mutable.Set[String]()
    def jätäPois(virhe: LoadErrorResult): Unit =
      logger.warn(s"Massaluovutuksen ${writer.queryId} csv-tiedostoista jätettiin pois opiskeluoikeus ${virhe.oid}: ${virhe.error}")
    forEachOppijanOpiskeluoikeudet(application, filters, oppijaOids) { (oppijaOid, masterOid, kaikkiRivit) =>
      val rivit = kaikkiRivit.filter(row => käsitellyt.add(row.oid))
      rivit.foreach { row =>
        if (row.mitätöity) {
          OpiskeluoikeusLoaderRowBuilder
            .buildRowMitätöity(row)
            .fold(jätäPois, mitätöityOpiskeluoikeusCsv.put)
        } else {
          OpiskeluoikeusLoaderRowBuilder
            .buildKoskiRow(row, masterOid, includeAikajaksot, includeOsasuoritukset)
            .fold(jätäPois, { rows =>
              opiskeluoikeusCsv.put(rows.rOpiskeluoikeusRow)
              rows.rPäätasonSuoritusRows.foreach(row => päätasonSuoritusCsv.put(new CsvPäätasonSuoritus(row)))
              if (includeOsasuoritukset) {
                rows.rOsasuoritusRows.foreach(row => osasuoritusCsv.put(new CsvOsauoritus(row)))
              }
              if (includeAikajaksot) {
                opiskeluoikeudenAikajaksoCsv.put(rows.rOpiskeluoikeusAikajaksoRows)
                esiopetuksenAikajaksoCsv.put(rows.esiopetusOpiskeluoikeusAikajaksoRows)
              }
            })
        }
      }
      if (rivit.nonEmpty) auditLogOppija(masterOid.getOrElse(oppijaOid), rivit.map(_.oid), writer.queryId.toString, None)
    }

    opiskeluoikeusCsv.save()
    päätasonSuoritusCsv.save()
    osasuoritusCsv.save()
    opiskeluoikeudenAikajaksoCsv.save()
    esiopetuksenAikajaksoCsv.save()
    mitätöityOpiskeluoikeusCsv.save()
  }

  // Yksi json-tiedosto oppijaa kohden, opiskeluoikeudet ryhmiteltynä master-henkilön alle
  protected def fetchDataAsJson(
    application: KoskiApplication,
    writer: QueryResultWriter,
    organisaatiot: OrganisaationAlaisetOrganisaatiot,
  )(implicit user: KoskiSpecificSession): Either[String, Unit] = QueryResourceManager(logger) { _ =>
    val db = getDb(application)
    val filters = defaultBaseFilter(organisaatiot)
    val oppijaOids = getOppijaOids(db, filters).toList
    val masterHenkilöt = retryWithInterval(5, 5.seconds.toMillis) {
      application.opintopolkuHenkilöFacade.findMasterOppijatWithSlaveOids(oppijaOids).values.toList.distinctBy(_.oid)
    }

    forEachHenkilöAndOpiskeluoikeudet(application, filters, masterHenkilöt) { (henkilö, rivit) =>
      val opiskeluoikeudet = rivit.map(MassaluovutusUtils.toKoskeenTallennettavaOpiskeluoikeus(application, logger))
      writer.putJson(henkilö.oid, MassaluovutusOppija(
        henkilö = application.henkilöRepository.oppijaHenkilöToTäydellisetHenkilötiedot(henkilö),
        linkitetytOidit = henkilö.linkitetytOidit,
        opiskeluoikeudet = opiskeluoikeudet,
      ))
      auditLogOppija(henkilö.oid, opiskeluoikeudet.flatMap(_.oid), writer.queryId.toString, Some(writer.jsonFileName(henkilö.oid)))
    }
  }

  private def includeMitätöidyt(implicit session: KoskiSpecificSession): Boolean = mitätöidyt.contains(true)
}
