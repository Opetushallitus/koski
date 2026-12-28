package fi.oph.koski.opiskeluoikeus

import fi.oph.koski.config.KoskiApplication
import fi.oph.koski.db.PostgresDriverWithJsonSupport.plainAPI._
import fi.oph.koski.db.{KoskiOpiskeluoikeusRow, KoskiTables}
import fi.oph.koski.json.JsonDiff.jsonDiff
import fi.oph.koski.koskiuser.KoskiSpecificSession
import fi.oph.koski.log.Logging
import fi.oph.koski.schema.{AmmatillinenTutkintoKoulutus, KoskeenTallennettavaOpiskeluoikeus, OidHenkilö, Oppija}
import org.json4s.JsonAST.JString

import scala.concurrent.duration.DurationInt
import scala.util.control.NonFatal

/**
 * TOR-2870: Kertaluonteinen korjaus. Poista, kun ajettu tuotannossa.
 *
 * Käynnistetään omana ECS-taskinaan ympäristömuuttujalla KORJAA_PERUSTEIDEN_NIMET=dryrun|save.
 * Voi ajaa uudestaan: jo korjattuja opiskeluoikeuksia ei tallenneta toiseen kertaan.
 */
class LinkitettyjenPerusteidenNimienKorjaus(
  application: KoskiApplication,
  tallennustenVäliMs: Long = 1000
) extends Logging {
  import LinkitettyjenPerusteidenNimienKorjaus._
  import Tulos._

  private implicit val user: KoskiSpecificSession = KoskiSpecificSession.systemUser

  def runAndShutdown(dryRun: Boolean): Unit = {
    try {
      run(dryRun)
    } catch {
      case NonFatal(e) => logger.error(e)("Perusteiden nimien korjaus keskeytyi odottamattomasti")
    }
    Thread.sleep(60000) // Varmistetaan, että lokit ehtivät Cloudwatchiin
    sys.exit()
  }

  def run(dryRun: Boolean): Map[String, Map[Tulos, Int]] = {
    val kohteet = findKohteet()
    logger.info(s"Perusteiden nimien korjaus alkaa (dryRun=$dryRun): ${kohteet.map(_._2.size).sum} opiskeluoikeutta tarkistettavana")

    // Yksi diaarinumero kerrallaan, jotta perusteet löytyvät ePerusteet-välimuistista
    val tulokset = kohteet.map { case (diaarinumero, oidit) =>
      val lukumäärät = oidit.map(korjaaTaiKirjaaVirhe(_, dryRun)).groupBy(identity).view.mapValues(_.size).toMap
      logger.info(s"Perusteiden nimien korjaus (dryRun=$dryRun) $diaarinumero: ${format(lukumäärät)}")
      diaarinumero -> lukumäärät
    }

    val yhteensä = tulokset.flatMap(_._2).groupMapReduce(_._1)(_._2)(_ + _)
    logger.info(s"Perusteiden nimien korjaus valmis (dryRun=$dryRun): ${format(yhteensä)}")
    tulokset.toMap
  }

  private def findKohteet(): Seq[(String, Seq[String])] = {
    val diaarinumerot = korjattavatPerusteet.map(_._1).distinct
    val rivit = application.raportointiGenerointiDatabase.runDbSync(sql"""
      SELECT DISTINCT
        osa.data -> 'tutkinto' ->> 'perusteenDiaarinumero',
        osa.data -> 'tutkinto' -> 'tunniste' ->> 'koodiarvo',
        osa.opiskeluoikeus_oid
      FROM r_paatason_suoritus pts
      JOIN r_osasuoritus osa ON osa.paatason_suoritus_id = pts.paatason_suoritus_id
      WHERE pts.suorituksen_tyyppi IN ('ammatillinentutkinto', 'ammatillinentutkintoosittainen',
                                       'ahvenanmaanammatillinentutkinto', 'ahvenanmaanammatillinentutkintoosittainen')
        AND osa.suorituksen_tyyppi = 'ammatillisentutkinnonosa'
        AND osa.ylempi_osasuoritus_id IS NULL
        AND osa.data -> 'tutkinto' ->> 'perusteenDiaarinumero' = any($diaarinumerot)
    """.as[(String, String, String)], timeout = 2.hours)

    rivit
      .collect { case (diaarinumero, koulutuskoodi, oid) if korjattavatPerusteet.contains(diaarinumero -> koulutuskoodi) => oid -> diaarinumero }
      .groupMapReduce(_._1)(_._2)((a, b) => if (a < b) a else b) // Jokainen opiskeluoikeus käsitellään ja tallennetaan vain kerran
      .toSeq
      .groupMap(_._2)(_._1)
      .toSeq
      .sortBy(_._1)
  }

  private def korjaaTaiKirjaaVirhe(oid: String, dryRun: Boolean): Tulos =
    try {
      korjaa(oid, dryRun)
    } catch {
      case NonFatal(e) =>
        logger.error(e)(s"Perusteen nimen korjaus epäonnistui opiskeluoikeudelle $oid")
        Virhe
    }

  private def korjaa(oid: String, dryRun: Boolean): Tulos =
    application.opiskeluoikeusRepository.findByOid(oid) match {
      case Left(_) => EiLöydy
      case Right(row) if row.mitätöity || row.poistettu => EiLöydy
      case Right(row) => row.toOpiskeluoikeus match {
        case Left(_) =>
          logger.error(s"Perusteen nimen korjaus epäonnistui, opiskeluoikeutta $oid ei voi lukea")
          Virhe
        case Right(vanha) =>
          val uusi = application.ePerusteetFiller.korjaaLinkitettyjenPerusteidenNimet(vanha, onKorjattava)
          if (uusi == vanha) {
            EiMuutettavaa
          } else if (!muuttaaVainPerusteidenNimiä(row, uusi)) {
            logger.warn(s"Perusteen nimen korjaus ohitettu, tallennus muuttaisi muutakin opiskeluoikeudessa $oid")
            MuuttaisiMuutakin
          } else if (dryRun) {
            Korjattava
          } else {
            tallenna(row, uusi)
          }
      }
    }

  private def tallenna(row: KoskiOpiskeluoikeusRow, uusi: KoskeenTallennettavaOpiskeluoikeus): Tulos = {
    // Vanha data ei välttämättä läpäise nykyisiä validaatioita. Versionumero estää samanaikaisten muutosten ylikirjoittamisen.
    val tulos = application.oppijaFacade.createOrUpdate(
      Oppija(OidHenkilö(row.oppijaOid), List(uusi)),
      allowUpdate = true,
      skipGlobaaliValidation = true,
      skipValidations = true
    )
    Thread.sleep(tallennustenVäliMs)
    tulos match {
      case Right(_) => Korjattu
      case Left(status) =>
        logger.error(s"Perusteen nimen korjauksen tallennus epäonnistui opiskeluoikeudelle ${row.oid}: ${status.statusCode} ${status.errors.map(_.key).mkString(", ")}")
        Virhe
    }
  }

  // Vanhan datan lukeminen ja kirjoittaminen voi normalisoida myös muita kenttiä
  private def muuttaaVainPerusteidenNimiä(row: KoskiOpiskeluoikeusRow, uusi: KoskeenTallennettavaOpiskeluoikeus): Boolean = {
    val (uusiData, _, _, _, _, _, _, _, _, _, _) = KoskiTables.KoskiOpiskeluoikeusTable.updatedFieldValues(uusi, row.versionumero + 1)
    jsonDiff(row.data, uusiData).arr
      .flatMap(muutos => List(muutos \ "path", muutos \ "from"))
      .collect { case JString(polku) => polku }
      .forall(_.matches(perusteenNimenPolku))
  }

  private def onKorjattava(tutkinto: AmmatillinenTutkintoKoulutus): Boolean =
    tutkinto.perusteenDiaarinumero.exists(diaarinumero => korjattavatPerusteet.contains(diaarinumero -> tutkinto.tunniste.koodiarvo))

  private def format(lukumäärät: Map[Tulos, Int]): String =
    lukumäärät.toSeq.sortBy(_._1.id).map { case (tulos, n) => s"$tulos=$n" }.mkString(", ")
}

object LinkitettyjenPerusteidenNimienKorjaus {
  object Tulos extends Enumeration {
    type Tulos = Value
    val Korjattu, Korjattava, EiMuutettavaa, MuuttaisiMuutakin, EiLöydy, Virhe = Value
  }

  private val perusteenNimenPolku = "/suoritukset/\\d+/osasuoritukset/\\d+/tutkinto/perusteenNimi(/.*)?"

  // Diaarinumero ja koulutuskoodi. Listalta puuttuvat tarkoituksella parit, joissa ne kuuluvat selvästi eri
  // tutkinnoille: niissä siirretty tieto on virheellinen, eikä nimen vaihtaminen korjaisi sitä.
  val korjattavatPerusteet: Seq[(String, String)] = Seq(
    "59/011/2014" -> "331101",
    "OPH-2762-2017" -> "351301",
    "77/011/2014" -> "351407",
    "26/011/2015" -> "351407",
    "2/011/2013" -> "374115",
    "39/011/2014" -> "351301",
    "75/011/2014" -> "361201",
    "52/011/2016" -> "384501",
    "44/011/2006" -> "384501",
    "30/011/2011" -> "374111",
    "25/011/2015" -> "351502",
    "40/011/2012" -> "364902",
    "24/011/2015" -> "351101",
    "38/011/2015" -> "334120",
    "OPH-945-2017" -> "355413",
    "47/011/2012" -> "477101",
    "57/011/2016" -> "351701",
    "12/011/2011" -> "384112",
    "12/011/2015" -> "487103",
    "13/011/2016" -> "487102",
    "22/011/2015" -> "371101",
    "4/011/2005" -> "358412",
    "26/011/2006" -> "355201",
    "34/011/2013" -> "354803",
    "OPH-2690-2017" -> "417101",
    "5/011/2015" -> "039993",
    "OPH-1092-2017" -> "374124",
    "42/011/2006" -> "384201",
    "14/011/2003" -> "357802",
    "38/011/2013" -> "324129",
    "21/011/2015" -> "371113",
    "63/011/2010" -> "374120",
    "44/011/2014" -> "381142",
    "23/011/2012" -> "487103",
    "50/011/2014" -> "351108",
    "22/011/2011" -> "355412",
    "87/011/2014" -> "351703",
    "52/011/2014" -> "321604",
    "5/011/2005" -> "355413",
    "47/011/2014" -> "381342",
    "44/011/2005" -> "487102",
    "29/011/2007" -> "337109",
    "17/011/2013" -> "354102",
    "63/011/2010" -> "374112",
    "OPH-2538-2017" -> "321603",
    "49/011/2014" -> "381141",
    "3/011/2015" -> "487202",
    "72/011/2014" -> "351801",
    "1/011/2015" -> "458103",
    "OPH-2702-2017" -> "334121",
    "OPH-2788-2017" -> "355201",
    "84/011/2014" -> "341101",
    "8/011/2014" -> "417101",
    "70/011/2014" -> "381241",
    "38/011/2014" -> "321604",
    "OPH-2679-2017" -> "334120",
    "OPH-2656-2017" -> "487501",
    "OPH-1225-2018" -> "457112",
    "OPH-1156-2018" -> "487103",
    "OPH-2724-2017" -> "457405",
    "OPH-2626-2017" -> "427116",
    "OPH-2626-2017" -> "327116"
  )
}
