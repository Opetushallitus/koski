package fi.oph.koski.massaluovutus.aiemmatopiskeluoikeudet

import fi.oph.koski.config.{Environment, KoskiApplication}
import fi.oph.koski.db.KoskiOpiskeluoikeusRowImplicits._
import fi.oph.koski.db.PostgresDriverWithJsonSupport.plainAPI._
import fi.oph.koski.db._
import fi.oph.koski.henkilo.{Hetu, KoskiSpecificMockOppijat, LaajatOppijaHenkilöTiedot}
import fi.oph.koski.http.{HttpStatus, KoskiErrorCategory}
import fi.oph.koski.json.{JsonManipulation, SensitiveAndRedundantDataFilter, SensitiveDataAllowed}
import fi.oph.koski.koskiuser.{AccessType, KoskiSpecificSession, Rooli, Session}
import fi.oph.koski.log.AuditLogMessage.AuditLogMessageField
import fi.oph.koski.log.{KoskiAuditLogMessageField, KoskiOperation, Logging, OpiskeluoikeusOiditAuditLog}
import fi.oph.koski.massaluovutus.MassaluovutusUtils.{QueryResourceManager, auditlokinKentät}
import fi.oph.koski.massaluovutus.organisaationopiskeluoikeudet.{CsvOsauoritus, CsvPäätasonSuoritus, CsvResultFile, MassaluovutusOppija}
import fi.oph.koski.massaluovutus.{CsvRecordWithoutFields, KoulutuksenjärjestäjienMassaluovutusQueryParameters, MassaluovutusException, MassaluovutusResultSchema, MassaluovutusUtils, QueryFormat, QueryResultWriter}
import fi.oph.koski.opiskeluoikeus.OpiskeluoikeusQueryContext
import fi.oph.koski.organisaatio.{MockOrganisaatiot, OrganisaationAlaisetOrganisaatiot}
import fi.oph.koski.raportointikanta.OpiskeluoikeusLoaderRowBuilder
import fi.oph.koski.schema._
import fi.oph.koski.schema.annotation.{Deprecated, EnumValues, HiddenFromAiemmatOpiskeluoikeudet}
import fi.oph.koski.util.Retry.retryWithInterval
import fi.oph.scalaschema.{Property, Serializer}
import fi.oph.scalaschema.annotation.{Description, Title}
import org.json4s.JValue

import java.time.LocalDate
import scala.concurrent.duration.DurationInt
import scala.util.Using

@Title("Tiedonvaihtotyökalu oppijan siirtymä- ja nivelvaiheisiin")
@Description("Oppilaitos saa siirtymä- ja nivelvaiheessa olevien uusien opiskelijoidensa aiemmat opinnot muilta koulutuksen järjestäjiltä.")
@Description("Palauttaa annettujen, oppilaitoksen nykyisten opiskelijoiden kaikki esi-, perus-, perusopetukseen valmistavan, ammatillisen, lukio-, TUVA-, IB-, EB-, DIA-, International School- ja European School of Helsinki -koulutuksen opiskeluoikeudet: aiemmat, nykyiset ja tulevat, sekä muiden organisaatioiden että oppilaitoksen omat.")
@Description("Oppijat annetaan henkilötunnuksina tai oppijanumeroina. Jokaisen annetun oppijan on oltava oppilaitoksen nykyinen opiskelija ja alle 18-vuotias tai kyselyn tekovuonna 18 vuotta täyttävä, muuten koko kysely hylätään ja vastaus kertoo, mitkä oppijat eivät täytä ehtoja. Nykyinen opiskelija on oppija, jolla on kyselyn oppilaitoksessa päättymätön, myös vasta tulevaisuudessa alkava, jonkin näistä koulutusmuodoista opiskeluoikeus. Kysely tehdään aina yhdelle oppilaitokselle.")
@Description("Esiopetustasoiset tiedot eli esiopetuksen opiskeluoikeudet sekä International Schoolin explorer-vuosiluokka ja Helsingin eurooppalaisen koulun nursery-vuosiluokat palautetaan vain, jos oppija on kyselyn oppilaitoksessa esi- tai perusopetustasoinen (myös perusopetukseen valmistavan opetuksen) opiskelija. International Schoolissa ja eurooppalaisessa koulussa taso päätellään nykyisen opiskeluoikeuden uusimmasta vuosiluokasta: PYP ja MYP 6–9 sekä nursery, primary ja S1–S4 ovat perusopetustasoa, MYP 10, Diploma ja S5–S7 toista astetta. Oppilaitoksen omaa nykyistä opiskeluoikeutta ei karsita.")
@Description("Kysely on käytettävissä palvelukäyttäjälle, jolla on kyselyn oppilaitoksessa lukuoikeus ja AIEMMAT_OPISKELUOIKEUDET-käyttöoikeus, sekä Opetushallituksen pääkäyttäjälle. Palautettavat koulutusmuodot eivät riipu käyttäjän omista koulutusmuotokohtaisista käyttöoikeuksista, vaan ainoastaan tästä roolista. Arkaluontoiset tiedot palautetaan aina. Skeemassa HiddenFromAiemmatOpiskeluoikeudet-merkinnällä varustetut kentät (esim. vankilaopetuksessa ja käyttäytymisenArvio), vanhentuneiksi (Deprecated) merkityt kentät sekä RedundantData-merkityt kentät, joita KOSKI ei tallenna, jätetään pois.")
trait MassaluovutusQueryAiemmatOpiskeluoikeudet extends KoulutuksenjärjestäjienMassaluovutusQueryParameters with DatabaseConverters with Logging {
  import MassaluovutusQueryAiemmatOpiskeluoikeudet._

  @EnumValues(Set("aiemmatOpiskeluoikeudet"))
  def `type`: String
  def organisaatioOid: Organisaatio.Oid
  def hetut: Option[List[String]]
  def oppijaOidit: Option[List[String]]
  def koulutusmuoto: Option[List[String]]

  protected def withKoulutusmuoto(koulutusmuoto: Option[List[String]]): MassaluovutusQueryAiemmatOpiskeluoikeudet

  protected def writeResults(application: KoskiApplication, writer: QueryResultWriter, oppijamäärä: Int, oppijat: Iterator[PalautettavaOppija])(implicit user: KoskiSpecificSession, manager: Using.Manager): Unit

  override def run(application: KoskiApplication, writer: QueryResultWriter)(implicit user: Session with SensitiveDataAllowed): Either[String, Unit] =
    withKoskiSpecificSession { implicit u =>
      QueryResourceManager(logger) { implicit manager =>
        val db = application.replicaDatabase.db
        // Virheviestiin vain virheavaimet: tunnisteet kerrottiin jo kyselyn luonnin 400-vastauksessa, eikä niitä haluta lokiin
        val opiskelijat = haeNykyisetOpiskelijat(application, LocalDate.now(), onrYritykset = 5)
          .fold(status => throw new MassaluovutusException(s"Kyselyn oppijat eivät enää täytä ehtoja: ${status.errors.map(_.key).distinct.mkString(", ")}"), identity)

        writeResults(application, writer, opiskelijat.size, opiskelijat.iterator.map { opiskelija =>
          val henkilö = opiskelija.henkilö
          // Esiopetustasoisten tietojen oikeus päätellään kaikista omista opiskeluoikeuksista, ei vain pyydetyistä koulutusmuodoista
          val kaikki = haeOpiskeluoikeudet(db, henkilö).map(row => (row, MassaluovutusUtils.toKoskeenTallennettavaOpiskeluoikeus(application, logger)(row)))
          val oma = (oo: KoskeenTallennettavaOpiskeluoikeus) => oo.oid.exists(opiskelija.omatOpiskeluoikeusOidit)
          val esiopetustasoisetSallittu = kaikki.exists { case (_, oo) => oma(oo) && oikeuttaaEsiopetustasoisiinTietoihin(oo) }
          val opiskeluoikeudet = kaikki
            .filter { case (_, oo) => pyydetytKoulutusmuodot.contains(oo.tyyppi.koodiarvo) }
            .flatMap { case (row, oo) =>
              (if (esiopetustasoisetSallittu || oma(oo)) Some(oo) else ilmanEsiopetustasoisiaTietoja(oo)).map(PalautettavaOpiskeluoikeus(row, _))
            }
          PalautettavaOppija(henkilö, opiskeluoikeudet)
        })
      }
    }

  override def queryAllowed(application: KoskiApplication)(implicit user: Session): Boolean = withKoskiSpecificSession { u =>
    // Suljettu tuotannossa, kunnes OPH on vahvistanut palautettavat kentät ja ensimmäinen käyttöoikeusryhmä on perustettu
    !Environment.isProdEnvironment(application.config) && (
      u.isRoot || (
        u.isPalvelukäyttäjä
          && u.organisationOids(AccessType.read).contains(organisaatioOid)
          && u.hasRoleInOrganisaatio(Rooli.AIEMMAT_OPISKELUOIKEUDET, organisaatioOid)
      )
    )
  }

  override def fillAndValidate(implicit user: Session): Either[HttpStatus, MassaluovutusQueryAiemmatOpiskeluoikeudet] = {
    val tuntemattomat = koulutusmuoto.toList.flatten.filterNot(sallitutKoulutusmuodot.contains)
    if (annetutHetut.isEmpty && annetutOidit.isEmpty) {
      Left(KoskiErrorCategory.badRequest.massaluovutus.eiOppijoita())
    } else if (koulutusmuoto.exists(_.isEmpty)) {
      Left(KoskiErrorCategory.badRequest(s"Tyhjä koulutusmuotolista. Jätä kenttä pois, jos haluat kaikki sallitut: ${sallitutKoulutusmuodot.mkString(", ")}"))
    } else if (tuntemattomat.nonEmpty) {
      Left(KoskiErrorCategory.badRequest(s"Tuntematon koulutusmuoto: ${tuntemattomat.mkString(", ")}. Sallitut arvot: ${sallitutKoulutusmuodot.mkString(", ")}"))
    } else {
      Right(withKoulutusmuoto(koulutusmuoto.orElse(Some(sallitutKoulutusmuodot))))
    }
  }

  // Oppilaitosehto tarkistetaan vasta käyttöoikeuksien jälkeen, jotta vastaus on sama 400 kaikille, joilla olisi oikeus kyselyyn
  override def validateWithApplication(application: KoskiApplication)(implicit user: Session): Either[HttpStatus, MassaluovutusQueryAiemmatOpiskeluoikeudet] = user match {
    case u: KoskiSpecificSession =>
      val onOppilaitos = application.organisaatioRepository.getOrganisaatio(organisaatioOid).exists(_.toOppilaitos.isDefined)
      if (onOppilaitos) haeNykyisetOpiskelijat(application, LocalDate.now(), onrYritykset = 1)(u).map(_ => this)
      else Left(KoskiErrorCategory.badRequest.massaluovutus.eiOppilaitos())
    case _ => Left(KoskiErrorCategory.forbidden())
  }

  private def annetutHetut: List[String] = hetut.toList.flatten
  private def annetutOidit: List[String] = oppijaOidit.toList.flatten

  // Sama tarkistus ajetaan kyselyä luotaessa (hylkäys 400-vastauksena) ja uudelleen kyselyä suoritettaessa
  private def haeNykyisetOpiskelijat(application: KoskiApplication, tänään: LocalDate, onrYritykset: Int)(implicit user: KoskiSpecificSession): Either[HttpStatus, List[NykyinenOpiskelija]] =
    HttpStatus.foldEithers(annetutHetut.map(application.hetu.validate)).flatMap { _ =>
      val onr = application.opintopolkuHenkilöFacade
      def onrHaku[T](haku: => T): T = retryWithInterval(onrYritykset, 5.seconds.toMillis)(haku)
      // Kaksi eräkutsua oppijanumerorekisteriin hetukohtaisten kutsujen sijaan
      val oidHetulla: Map[String, String] = annetutHetut.grouped(onrEräkoko)
        .flatMap(erä => onrHaku(onr.findOppijatByHetusNoSlaveOids(erä)))
        .flatMap(h => h.hetu.map(_ -> h.oid))
        .toMap
      val masteritOidilla: Map[String, LaajatOppijaHenkilöTiedot] = (oidHetulla.values.toList ++ annetutOidit).distinct.grouped(onrEräkoko)
        .flatMap(erä => onrHaku(onr.findMasterOppijatWithSlaveOids(erä)))
        .toMap
      val annetut: List[(String, Option[LaajatOppijaHenkilöTiedot])] =
        annetutHetut.map(hetu => hetu -> oidHetulla.get(hetu).flatMap(masteritOidilla.get)) ++
          annetutOidit.map(oid => oid -> masteritOidilla.get(oid))
      val henkilöt = annetut.flatMap(_._2).distinctBy(_.oid)

      val organisaatiot = application.organisaatioService.organisaationAlaisetOrganisaatiot(organisaatioOid)
      val omatOpiskeluoikeudet = haeOmatOpiskeluoikeudet(application.replicaDatabase.db, organisaatiot, henkilöt.flatMap(_.kaikkiOidit), tänään)
      val opiskelijat = henkilöt.flatMap { henkilö =>
        val omat = omatOpiskeluoikeudet.filter(oo => henkilö.kaikkiOidit.contains(oo.oppijaOid))
        Option.when(omat.nonEmpty)(NykyinenOpiskelija(henkilö, omat.map(_.oid).toSet))
      }
      val opiskelijaOidit = opiskelijat.map(_.henkilö.oid).toSet

      // Tuntematonta tunnistetta ei eroteta muusta kuin nykyisestä opiskelijasta, jottei vastaus paljasta, onko henkilö rekisterissä.
      // Samasta syystä ikä tarkistetaan vain nykyisiltä opiskelijoilta.
      val eiNykyiset = annetut.collect { case (tunniste, henkilö) if !henkilö.exists(h => opiskelijaOidit.contains(h.oid)) => tunniste }
      val täysiIkäiset = annetut.collect { case (tunniste, Some(henkilö)) if opiskelijaOidit.contains(henkilö.oid) && täyttänyt18EnnenVuotta(henkilö, tänään.getYear) => tunniste }
      HttpStatus.fold(
        HttpStatus.validate(eiNykyiset.isEmpty)(KoskiErrorCategory.badRequest.massaluovutus.eiNykyinenOpiskelija(s"Ei oppilaitoksen nykyisiä opiskelijoita: ${eiNykyiset.mkString(", ")}")),
        HttpStatus.validate(täysiIkäiset.isEmpty)(KoskiErrorCategory.badRequest.massaluovutus.täyttänyt18EnnenKyselyvuotta(s"Täyttänyt 18 vuotta ennen vuotta ${tänään.getYear}: ${täysiIkäiset.mkString(", ")}")),
      ).toEither.map(_ => opiskelijat)
    }

  // Syntymäaikaa vailla oleva oppija hylätään, koska ehtoa ei voi tarkistaa
  private def täyttänyt18EnnenVuotta(henkilö: LaajatOppijaHenkilöTiedot, vuosi: Int): Boolean =
    !henkilö.syntymäaika.orElse(henkilö.hetu.flatMap(Hetu.toBirthday)).exists(_.getYear >= vuosi - 18)

  private def haeOmatOpiskeluoikeudet(db: DB, organisaatiot: OrganisaationAlaisetOrganisaatiot, oppijaOidit: List[String], tänään: LocalDate)(implicit user: KoskiSpecificSession): Seq[OmaOpiskeluoikeus] = {
    val koulutusmuodot = sallitutKoulutusmuodot.intersect(user.sallitutTyypit(List(organisaatioOid)).toOpiskeluoikeudenTyypit.toList)
    QueryMethods.runDbSync(db, SQLHelpers.concatMany(
      Some(sql"""
        SELECT oid, oppija_oid
        FROM opiskeluoikeus
        WHERE NOT poistettu AND NOT mitatoity
          AND oppija_oid = ANY($oppijaOidit)
          AND koulutusmuoto = ANY($koulutusmuodot)
          AND (paattymispaiva IS NULL OR paattymispaiva > $tänään)
          AND
      """),
      Some(MassaluovutusUtils.organisaatioFilter(organisaatiot)),
    ).as[(String, String)])
      .map { case (oid, oppijaOid) => OmaOpiskeluoikeus(oid, oppijaOid) }
  }

  private def pyydetytKoulutusmuodot: List[String] = koulutusmuoto.getOrElse(sallitutKoulutusmuodot)

  // Kaikki oppijan opiskeluoikeudet sallituissa koulutusmuodoissa päivämääristä riippumatta: aiemmat, nykyiset ja tulevat.
  // Tarkoituksella ei rajata käyttäjän omilla koulutusmuoto-oikeuksilla (toisin kuin nykyisten opiskelijoiden haussa):
  // esim. lukio tarvitsee opiskelijoidensa perusopetuksen tiedot, vaikka sillä ei ole perusopetuksen käyttöoikeutta.
  private def haeOpiskeluoikeudet(db: DB, henkilö: LaajatOppijaHenkilöTiedot): Seq[KoskiOpiskeluoikeusRow] =
    QueryMethods.runDbSync(db, sql"""
        SELECT *
        FROM opiskeluoikeus
        WHERE NOT poistettu AND NOT mitatoity
          AND oppija_oid = ANY(${henkilö.kaikkiOidit})
          AND koulutusmuoto = ANY($sallitutKoulutusmuodot)
        ORDER BY alkamispaiva
      """.as[KoskiOpiskeluoikeusRow])

  protected def auditLog(oppijaOid: String, opiskeluoikeusOidit: Seq[String], queryId: String, tiedosto: Option[String])(implicit user: KoskiSpecificSession): Unit =
    OpiskeluoikeusOiditAuditLog.log(
      KoskiOperation.AIEMMAT_OPISKELUOIKEUDET_KATSOMINEN,
      oppijaOid,
      opiskeluoikeusOidit,
      auditlokinKentät(queryId, tiedosto) ++ Map[AuditLogMessageField, String](
        KoskiAuditLogMessageField.juuriOrganisaatio -> organisaatioOid,
        KoskiAuditLogMessageField.hakuEhto -> OpiskeluoikeusQueryContext.queryForAuditLog(Map(
          "organisaatio" -> List(organisaatioOid),
          "koulutusmuoto" -> koulutusmuoto.toList.flatten,
        )),
      ),
    )
}

@Title("(JSON)")
@Description("Tulostiedostot vastaavat organisaationOpiskeluoikeudet-kyselyn json-muotoa: yksi tiedosto oppijaa kohden. Vastauksen skeema, josta on karsittu muut koulutusmuodot sekä pois jätettävät kentät, on saatavana <a href=\"/koski/json-schema-viewer/?schema=aiemmat-opiskeluoikeudet-result.json\">täältä.</a>")
case class MassaluovutusQueryAiemmatOpiskeluoikeudetJson(
  `type`: String = "aiemmatOpiskeluoikeudet",
  @EnumValues(Set(QueryFormat.json))
  format: String = QueryFormat.json,
  @Description("Oppilaitoksen oid, jonka nykyisten opiskelijoiden opiskeluoikeudet haetaan. Koulutustoimijan tai kunnan oidia ei hyväksytä.")
  organisaatioOid: Organisaatio.Oid,
  @Description("Haettavat oppijat henkilötunnuksina. Kentässä hetut tai oppijaOidit on annettava vähintään yksi oppija.")
  hetut: Option[List[String]] = None,
  @Description("Haettavat oppijat oppijanumeroina.")
  oppijaOidit: Option[List[String]] = None,
  @Description("Palautettavat koulutusmuodot. Oletuksena kaikki sallitut: esiopetus, perusopetus, perusopetukseenvalmistavaopetus, ammatillinenkoulutus, lukiokoulutus, tuva, ibtutkinto, ebtutkinto, diatutkinto, internationalschool, europeanschoolofhelsinki.")
  koulutusmuoto: Option[List[String]] = None,
) extends MassaluovutusQueryAiemmatOpiskeluoikeudet {
  import MassaluovutusQueryAiemmatOpiskeluoikeudet._

  protected def withKoulutusmuoto(koulutusmuoto: Option[List[String]]): MassaluovutusQueryAiemmatOpiskeluoikeudetJson = copy(koulutusmuoto = koulutusmuoto)

  protected def writeResults(application: KoskiApplication, writer: QueryResultWriter, oppijamäärä: Int, oppijat: Iterator[PalautettavaOppija])(implicit user: KoskiSpecificSession, manager: Using.Manager): Unit = {
    writer.predictFileCount(oppijamäärä)
    oppijat.foreach { case PalautettavaOppija(henkilö, opiskeluoikeudet) =>
      if (opiskeluoikeudet.isEmpty) {
        writer.skipFile()
      } else {
        writer.putJson(henkilö.oid, serialize(MassaluovutusOppija(
          henkilö = application.henkilöRepository.oppijaHenkilöToTäydellisetHenkilötiedot(henkilö),
          linkitetytOidit = henkilö.linkitetytOidit,
          opiskeluoikeudet = opiskeluoikeudet.map(_.opiskeluoikeus),
        )))
        auditLog(henkilö.oid, opiskeluoikeudet.flatMap(_.opiskeluoikeus.oid), writer.queryId.toString, Some(writer.jsonFileName(henkilö.oid)))
      }
    }
  }
}

@Title("(CSV)")
@Description("Tulostiedostot ovat organisaationOpiskeluoikeudet-kyselyn csv-muotoisia raportointikannan tiedostoja koko kyselylle, ja id-kentät ovat kyselykohtaisia. Niistä on jätetty pois sarakkeet, joiden tiedot tulevat pois jätettävistä kentistä, ja data-sarakkeiden json on karsittu samoin kuin json-muodossa. Lisäksi tiedosto henkilo.csv kertoo kunkin oppijan henkilötiedot, joilla annetut henkilötunnukset voi yhdistää muiden tiedostojen oppija_master_oid-sarakkeeseen. Tiedostoa ei luoda, jos se jää sisällöltään tyhjäksi.")
@Description(AiemmatOpiskeluoikeudetCsvDocumentation.fileDescriptionsAsHtml)
case class MassaluovutusQueryAiemmatOpiskeluoikeudetCsv(
  `type`: String = "aiemmatOpiskeluoikeudet",
  // Ei oletusarvoa, jotta formaatitta tehty kysely on edelleen json-muotoinen
  @EnumValues(Set(QueryFormat.csv))
  format: String,
  @Description("Oppilaitoksen oid, jonka nykyisten opiskelijoiden opiskeluoikeudet haetaan. Koulutustoimijan tai kunnan oidia ei hyväksytä.")
  organisaatioOid: Organisaatio.Oid,
  @Description("Haettavat oppijat henkilötunnuksina. Kentässä hetut tai oppijaOidit on annettava vähintään yksi oppija.")
  hetut: Option[List[String]] = None,
  @Description("Haettavat oppijat oppijanumeroina.")
  oppijaOidit: Option[List[String]] = None,
  @Description("Palautettavat koulutusmuodot. Oletuksena kaikki sallitut: esiopetus, perusopetus, perusopetukseenvalmistavaopetus, ammatillinenkoulutus, lukiokoulutus, tuva, ibtutkinto, ebtutkinto, diatutkinto, internationalschool, europeanschoolofhelsinki.")
  koulutusmuoto: Option[List[String]] = None,
  @Description("Jos true, ei kyselyllä luoda osasuoritustiedostoja")
  eiOsasuorituksia: Option[Boolean] = None,
  @Description("Jos true, ei kyselyllä luoda opiskeluoikeuden aikajaksotiedostoja")
  eiAikajaksoja: Option[Boolean] = None,
) extends MassaluovutusQueryAiemmatOpiskeluoikeudet {
  import MassaluovutusQueryAiemmatOpiskeluoikeudet._
  import MassaluovutusQueryAiemmatOpiskeluoikeudetCsv._

  protected def withKoulutusmuoto(koulutusmuoto: Option[List[String]]): MassaluovutusQueryAiemmatOpiskeluoikeudetCsv = copy(koulutusmuoto = koulutusmuoto)

  protected def writeResults(application: KoskiApplication, writer: QueryResultWriter, oppijamäärä: Int, oppijat: Iterator[PalautettavaOppija])(implicit user: KoskiSpecificSession, manager: Using.Manager): Unit = {
    val includeAikajaksot = !eiAikajaksoja.contains(true)
    val includeOsasuoritukset = !eiOsasuorituksia.contains(true)
    val henkilöCsv = writer.createCsv[AiemmatOpiskeluoikeudetHenkilöRow](henkilöTiedosto, None)
    val opiskeluoikeusCsv = CsvResultFile.opiskeluoikeudet.create(writer)
    val päätasonSuoritusCsv = CsvResultFile.päätasonSuoritukset.create(writer)
    val osasuoritusCsv = CsvResultFile.osasuoritukset.create(writer)
    val opiskeluoikeudenAikajaksoCsv = CsvResultFile.opiskeluoikeudenAikajaksot.create(writer)
    val esiopetuksenAikajaksoCsv = CsvResultFile.esiopetuksenOpiskeluoikeudenAikajaksot.create(writer)

    oppijat.filter(_.opiskeluoikeudet.nonEmpty).foreach { case PalautettavaOppija(henkilö, opiskeluoikeudet) =>
      val rivit = opiskeluoikeudet.map { case PalautettavaOpiskeluoikeus(row, oo) =>
        // Rivit muodostetaan karsitusta opiskeluoikeudesta, jotta pois jätetyt kentät eivät päädy data-sarakkeisiin
        // eivätkä vaikuta aikajaksojen rajoihin
        OpiskeluoikeusLoaderRowBuilder.buildKoskiRow(row.copy(data = serializeForStorage(oo)), Some(henkilö.oid), includeAikajaksot, includeOsasuoritukset)
          .fold(virhe => throw new MassaluovutusException(s"Opiskeluoikeuden ${virhe.oid} csv-rivien muodostus epäonnistui: ${virhe.error}"), identity)
      }
      henkilöCsv.put(AiemmatOpiskeluoikeudetHenkilöRow(application.henkilöRepository.oppijaHenkilöToTäydellisetHenkilötiedot(henkilö), henkilö.linkitetytOidit))
      rivit.foreach { rows =>
        opiskeluoikeusCsv.put(new CsvRecordWithoutFields(rows.rOpiskeluoikeusRow, poisjätettävätSarakkeet.opiskeluoikeus))
        rows.rPäätasonSuoritusRows.foreach(row => päätasonSuoritusCsv.put(new CsvPäätasonSuoritus(row)))
        if (includeOsasuoritukset) {
          rows.rOsasuoritusRows.foreach(row => osasuoritusCsv.put(new CsvOsauoritus(row)))
        }
        if (includeAikajaksot) {
          rows.rOpiskeluoikeusAikajaksoRows.foreach(row => opiskeluoikeudenAikajaksoCsv.put(new CsvRecordWithoutFields(row, poisjätettävätSarakkeet.opiskeluoikeudenAikajakso)))
          rows.esiopetusOpiskeluoikeusAikajaksoRows.foreach(row => esiopetuksenAikajaksoCsv.put(new CsvRecordWithoutFields(row, poisjätettävätSarakkeet.esiopetuksenAikajakso)))
        }
      }
      auditLog(henkilö.oid, opiskeluoikeudet.flatMap(_.opiskeluoikeus.oid), writer.queryId.toString, None)
    }

    henkilöCsv.save()
    opiskeluoikeusCsv.save()
    päätasonSuoritusCsv.save()
    osasuoritusCsv.save()
    opiskeluoikeudenAikajaksoCsv.save()
    esiopetuksenAikajaksoCsv.save()
  }
}

object MassaluovutusQueryAiemmatOpiskeluoikeudetCsv {
  val henkilöTiedosto = "henkilo"

  // Sarakkeet, joiden arvo tulee vain HiddenFromAiemmatOpiskeluoikeudet-kentistä. Karsitusta opiskeluoikeudesta
  // muodostettuna ne olisivat tyhjiä tai false, mikä näyttäisi oikealta tiedolta, joten ne jätetään kokonaan pois.
  object poisjätettävätSarakkeet {
    val opiskeluoikeus: Set[String] = Set("lisätiedotHenkilöstökoulutus")
    val opiskeluoikeudenAikajakso: Set[String] = Set("majoitus", "majoitusetu", "kuljetusetu", "sisäoppilaitosmainenMajoitus", "vaativanErityisenTuenYhteydessäJärjestettäväMajoitus", "vankilaopetuksessa")
    val esiopetuksenAikajakso: Set[String] = Set("tukimuodot", "majoitusetu", "kuljetusetu", "sisäoppilaitosmainenMajoitus")
  }
}

case class AiemmatOpiskeluoikeudetHenkilöRow(
  oppijaOid: String,
  hetu: Option[String],
  syntymäaika: Option[LocalDate],
  etunimet: String,
  kutsumanimi: String,
  sukunimi: String,
  äidinkieli: Option[String],
  kansalaisuus: Option[String],
  turvakielto: Option[Boolean],
  linkitetytOidit: String,
)

object AiemmatOpiskeluoikeudetHenkilöRow {
  def apply(henkilö: TäydellisetHenkilötiedot, linkitetytOidit: List[String]): AiemmatOpiskeluoikeudetHenkilöRow = AiemmatOpiskeluoikeudetHenkilöRow(
    oppijaOid = henkilö.oid,
    hetu = henkilö.hetu,
    syntymäaika = henkilö.syntymäaika,
    etunimet = henkilö.etunimet,
    kutsumanimi = henkilö.kutsumanimi,
    sukunimi = henkilö.sukunimi,
    äidinkieli = henkilö.äidinkieli.map(_.koodiarvo),
    kansalaisuus = henkilö.kansalaisuus.map(_.map(_.koodiarvo).mkString(";")),
    turvakielto = henkilö.turvakielto,
    linkitetytOidit = linkitetytOidit.mkString(";"),
  )
}

object AiemmatOpiskeluoikeudetCsvDocumentation {
  val fileDescriptionsAsHtml: String =
    "<ul>" +
      s"<li>${MassaluovutusQueryAiemmatOpiskeluoikeudetCsv.henkilöTiedosto}.csv (oppijan henkilötiedot: oppija_oid, hetu, syntymaaika, etunimet, kutsumanimi, sukunimi, aidinkieli, kansalaisuus, turvakielto ja linkitetyt_oidit puolipisteellä eroteltuina)</li>\n" +
      List(CsvResultFile.opiskeluoikeudet, CsvResultFile.päätasonSuoritukset, CsvResultFile.osasuoritukset, CsvResultFile.opiskeluoikeudenAikajaksot, CsvResultFile.esiopetuksenOpiskeluoikeudenAikajaksot)
        .map(d => s"<li>${d.fullName} (<a href=" + '"' + d.schemaUrl + '"' + s">${d.title}</a>)</li>")
        .mkString("\n") +
    "</ul>"
}

object MassaluovutusQueryAiemmatOpiskeluoikeudet {
  // Sekä palautettavat koulutusmuodot että ne, joiden opiskelijana oppija on kyselyn oppilaitoksen nykyinen opiskelija
  val sallitutKoulutusmuodot: List[String] = List("esiopetus", "perusopetus", "perusopetukseenvalmistavaopetus", "ammatillinenkoulutus", "lukiokoulutus", "tuva", "ibtutkinto", "ebtutkinto", "diatutkinto", "internationalschool", "europeanschoolofhelsinki")
  val onrEräkoko = 1000
  // Esiopetustasoiset tiedot palautetaan vain, jos oppija on kyselyn oppilaitoksessa esi- tai perusopetustasoinen opiskelija.
  // International Schoolissa ja ESH:ssa taso päätellään uusimmasta vuosiluokasta samoin rajoin kuin Valppaassa: MYP 10 ja S5 ovat jo toista astetta.
  def oikeuttaaEsiopetustasoisiinTietoihin(oo: KoskeenTallennettavaOpiskeluoikeus): Boolean = oo match {
    case _: EsiopetuksenOpiskeluoikeus | _: PerusopetuksenOpiskeluoikeus | _: PerusopetukseenValmistavanOpetuksenOpiskeluoikeus => true
    case oo: InternationalSchoolOpiskeluoikeus => uusinSuoritus(oo.suoritukset).exists {
      case _: PYPVuosiluokanSuoritus => true
      case s: MYPVuosiluokanSuoritus => s.koulutusmoduuli.tunniste.koodiarvo != "10"
      case _ => false
    }
    case oo: EuropeanSchoolOfHelsinkiOpiskeluoikeus => uusinSuoritus(oo.suoritukset).exists {
      case _: NurseryVuosiluokanSuoritus | _: PrimaryVuosiluokanSuoritus => true
      case s: SecondaryLowerVuosiluokanSuoritus => s.koulutusmoduuli.tunniste.koodiarvo != "S5"
      case _ => false
    }
    case _ => false
  }

  private def uusinSuoritus[S <: PäätasonSuoritus](suoritukset: List[S]): Option[S] =
    suoritukset.sortBy(s => (s.alkamispäivä.map(_.toEpochDay).getOrElse(Long.MinValue), s.vahvistus.isEmpty)).lastOption

  // Esiopetustasoiset tiedot: esiopetuksen opiskeluoikeus kokonaan, International Schoolin explorer- ja ESH:n nursery-vuosiluokat
  def ilmanEsiopetustasoisiaTietoja(oo: KoskeenTallennettavaOpiskeluoikeus): Option[KoskeenTallennettavaOpiskeluoikeus] = oo match {
    case _: EsiopetuksenOpiskeluoikeus => None
    case oo: InternationalSchoolOpiskeluoikeus =>
      val suoritukset = oo.suoritukset.filterNot(_.koulutusmoduuli.tunniste.koodiarvo == "explorer")
      Option.when(suoritukset.nonEmpty)(oo.copy(suoritukset = suoritukset))
    case oo: EuropeanSchoolOfHelsinkiOpiskeluoikeus =>
      val suoritukset = oo.suoritukset.filterNot(_.isInstanceOf[NurseryVuosiluokanSuoritus])
      Option.when(suoritukset.nonEmpty)(oo.copy(suoritukset = suoritukset))
    case oo => Some(oo)
  }

  // Sama sääntö ohjaa tulostiedoston serialisointia ja dokumentaation skeemaa: arkaluontoiset tiedot palautetaan
  // käyttäjän rooleista riippumatta, HiddenFromAiemmatOpiskeluoikeudet-, Deprecated- ja RedundantData-kentät jätetään pois
  private val sensitiveDataFilter = SensitiveAndRedundantDataFilter(SensitiveDataAllowed.SystemUser)
  def includeProperty(property: Property): Boolean =
    !property.metadata.exists(m => m.isInstanceOf[HiddenFromAiemmatOpiskeluoikeudet] || m.isInstanceOf[Deprecated]) &&
      !sensitiveDataFilter.shouldHideField(property.metadata)

  lazy val resultSchema: MassaluovutusResultSchema =
    MassaluovutusResultSchema(MassaluovutusOppija.schema, includeProperty, Some(sallitutKoulutusmuodot))
  lazy val schemaJson: JValue = resultSchema.json

  def serialize(value: AnyRef): JValue =
    Serializer.serialize(value, sensitiveDataFilter.serializationContext.copy(propertyProcessor = (_, property) => if (includeProperty(property)) List(property) else Nil))

  // Tallennusmuoto ilman laskettuja kenttiä, jotta karsitusta opiskeluoikeudesta voi muodostaa raportointikannan rivit
  def serializeForStorage(oo: KoskeenTallennettavaOpiskeluoikeus): JValue =
    JsonManipulation.removeFields(
      Serializer.serialize(oo, sensitiveDataFilter.serializationContext.copy(propertyProcessor = (schema, property) => KoskiSchema.skipComputedProperties(schema, property).filter(includeProperty))),
      Set("oid", "versionumero", "aikaleima"),
    )

  case class PalautettavaOpiskeluoikeus(row: KoskiOpiskeluoikeusRow, opiskeluoikeus: KoskeenTallennettavaOpiskeluoikeus)
  case class PalautettavaOppija(henkilö: LaajatOppijaHenkilöTiedot, opiskeluoikeudet: Seq[PalautettavaOpiskeluoikeus])

  private case class OmaOpiskeluoikeus(oid: String, oppijaOid: String)
  private case class NykyinenOpiskelija(henkilö: LaajatOppijaHenkilöTiedot, omatOpiskeluoikeusOidit: Set[String])
}

object MassaluovutusQueryAiemmatOpiskeluoikeudetDocumentation {
  def jsonExample: MassaluovutusQueryAiemmatOpiskeluoikeudetJson = MassaluovutusQueryAiemmatOpiskeluoikeudetJson(
    organisaatioOid = MockOrganisaatiot.stadinAmmattiopisto,
    hetut = KoskiSpecificMockOppijat.aiemmatAmmatillinen.hetu.map(List(_)),
    oppijaOidit = Some(List(KoskiSpecificMockOppijat.aiemmatLukio.oid)),
    koulutusmuoto = Some(List("perusopetus", "lukiokoulutus")),
  )

  def csvExample: MassaluovutusQueryAiemmatOpiskeluoikeudetCsv = MassaluovutusQueryAiemmatOpiskeluoikeudetCsv(
    format = QueryFormat.csv,
    organisaatioOid = MockOrganisaatiot.stadinAmmattiopisto,
    hetut = KoskiSpecificMockOppijat.aiemmatAmmatillinen.hetu.map(List(_)),
    oppijaOidit = Some(List(KoskiSpecificMockOppijat.aiemmatLukio.oid)),
  )
}
