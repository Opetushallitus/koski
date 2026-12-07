package fi.oph.koski.massaluovutus

import fi.oph.koski.db.PostgresDriverWithJsonSupport.api._
import fi.oph.koski.massaluovutus.organisaationopiskeluoikeudet.CsvResultFile
import fi.oph.koski.raportointikanta.RaportointiDatabaseSchema._
import fi.oph.koski.raportointikanta._
import fi.oph.koski.util.CsvFormatter
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

import scala.reflect.runtime.universe._

// CsvStream ja CsvRecord muodostavat otsikkorivin luokan kentistä (getDeclaredFields) ja arvot
// productIteratorista. Jos riviluokkaan lisätään val tai lazy val, otsikko ja arvot menevät ristiin.
class MassaluovutusCsvHeaderSpec extends AnyFreeSpec with Matchers {
  // Csv-otsikko -> raportointikannan sarake. Nimet ovat jo tuotannossa käytössä, joten niitä ei muuteta
  // ilman ilmoitusta luovutuksen käyttäjille. Uusia poikkeuksia ei saa tulla.
  private val vakiintuneetPoikkeukset = Map(
    "koulutusmoduuli_oppimaara_nimi" -> "koulutusmoduuli_oppimäärä_nimi",
    "erityisen_koulutus_tehtavan_jakso_tehtava_koodiarvo" -> "erityisen_koulutus_tehtävän_jakso_tehtävä_koodiarvo",
    "ulkomainen_vaihtoopiskelija" -> "ulkomainen_vaihto_opiskelija",
    "vaativan_erityisen_tuen_yhteydessa_jarjestettava_majoitus" -> "vaativan_erityisen_tuen_yhteydessa_jarjestettäva_majoitus",
    "opetuksen_jarjestaminen_vamman_sairauden_tai_rajoitteen_perusteella" -> "opetus_vamman_sairauden_tai_rajoitteen_perusteella",
    "mitatoity" -> "mitatoitu",
    "oppilaitoksen_nimi" -> "oppilaitos_nimi",
    "koulutustoimijan_nimi" -> "koulutustoimija_nimi",
  )

  private case class Tiedosto(riviluokka: Class[_], kentät: List[String], sarakkeet: Set[String]) {
    def otsikot: List[String] = riviluokka.getDeclaredFields.map(f => CsvFormatter.snakecasify(f.getName)).toList
  }

  private def tiedosto[R <: Product : TypeTag, T <: Table[R]](riviluokka: Class[R], taulu: TableQuery[T]): Tiedosto =
    Tiedosto(
      riviluokka,
      typeOf[R].decls.collectFirst { case m: MethodSymbol if m.isPrimaryConstructor => m }.get
        .paramLists.head.map(_.name.decodedName.toString),
      taulu.baseTableRow.create_*.map(_.name).toSet,
    )

  private val tiedostot = List(
    tiedosto(classOf[ROpiskeluoikeusRow], TableQuery[ROpiskeluoikeusTable]),
    tiedosto(classOf[RPäätasonSuoritusRow], TableQuery[RPäätasonSuoritusTable]),
    tiedosto(classOf[ROsasuoritusRow], TableQuery[ROsasuoritusTable]),
    tiedosto(classOf[ROpiskeluoikeusAikajaksoRow], TableQuery[ROpiskeluoikeusAikajaksoTable]),
    tiedosto(classOf[EsiopetusOpiskeluoikeusAikajaksoRow], TableQuery[EsiopetusOpiskeluoikeusAikajaksoTable]),
    tiedosto(classOf[RMitätöityOpiskeluoikeusRow], TableQuery[RMitätöityOpiskeluoikeusTable]),
  )

  "Otsikkorivi vastaa rivien arvoja" in {
    tiedostot.foreach { t =>
      withClue(t.riviluokka.getSimpleName) {
        t.riviluokka.getDeclaredFields.map(_.getName).toList shouldBe t.kentät
      }
    }
  }

  "Otsikot ovat raportointikannan sarakkeiden nimet vakiintuneita poikkeuksia lukuun ottamatta" in {
    tiedostot.foreach { t =>
      withClue(t.riviluokka.getSimpleName) {
        t.otsikot.map(o => vakiintuneetPoikkeukset.getOrElse(o, o)).toSet shouldBe t.sarakkeet
      }
    }
  }

  "Poikkeuslistalla on vain yhä voimassa olevia poikkeuksia" in {
    val kaikkiOtsikot = tiedostot.flatMap(_.otsikot).toSet
    vakiintuneetPoikkeukset.keySet.filterNot(kaikkiOtsikot.contains) shouldBe empty
  }

  "Jokainen tulostiedosto on tarkistettu" in {
    // Lisää uuden tiedoston riviluokka ja taulu tiedostot-listaan
    CsvResultFile.values.size shouldBe tiedostot.size
  }
}
