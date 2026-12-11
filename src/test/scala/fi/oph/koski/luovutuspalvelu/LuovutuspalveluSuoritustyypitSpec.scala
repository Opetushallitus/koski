package fi.oph.koski.luovutuspalvelu

import fi.oph.koski.KoskiApplicationForTests
import fi.oph.koski.documentation.Examples
import fi.oph.koski.json.JsonSerializer
import fi.oph.koski.luovutuspalvelu.kela.KelaOpiskeluoikeus
import fi.oph.koski.luovutuspalvelu.migri.{MigriOpiskeluoikeus, MigriSchema}
import fi.oph.koski.luovutuspalvelu.sdg.{SdgOpiskeluoikeus, SdgSchema}
import fi.oph.koski.luovutuspalvelu.ytl.{YtlOpiskeluoikeus, YtlSchema}
import fi.oph.koski.schema.{KoskiSchema, OpiskeluoikeudenTyyppi, Opiskeluoikeus}
import fi.oph.scalaschema.ExtractionContext
import org.json4s._
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

import scala.reflect.runtime.universe.TypeTag

// Kumppanit lukevat tallennetut opiskeluoikeudet suoraan omaan skeemaansa ohittaen listan alkiot, jotka eivät siihen
// sovi. Näin putoavat pois huomaamatta myös Koskeen myöhemmin lisättävät suoritustyypit. Tämä spec ajaa jokaisen
// dokumentaatioesimerkin kumppanin skeemaan ja vaatii, että pois putoavat suoritukset on lueteltu alla.
// Polku on opiskeluoikeuden tyyppi ja suoritustyyppien ketju pudonneeseen suoritukseen asti. Kenttä, jota kumppanin
// skeemassa ei ole lainkaan (esim. YTL:n osasuoritukset), on tietoinen rajaus eikä näy tässä. Luettaessa ei
// suodateta luottamuksellisia tietoja, joten kumppanin skeema yksin rajaa, mitä se saa.
class LuovutuspalveluSuoritustyypitSpec extends AnyFreeSpec with Matchers {
  private val ammatillisetEiTutkintoonJohtavat = Set(
    "ammatillinenkoulutus:/muuammatillinenkoulutus",
    "ammatillinenkoulutus:/nayttotutkintoonvalmistavakoulutus",
    "ammatillinenkoulutus:/telma",
    "ammatillinenkoulutus:/tutkinnonosaapienemmistäkokonaisuuksistakoostuvasuoritus",
    "ammatillinenkoulutus:/valma",
  )

  // "Selvitettävä": ei vielä tarkistettu tietoluovutussopimuksesta, voi olla skeeman virhe.
  private val droppedPaths: Map[String, Set[String]] = Map(
    "Kela" -> Set(
      "europeanschoolofhelsinki:/europeanschoolofhelsinkivuosiluokkanursery",
      "europeanschoolofhelsinki:/europeanschoolofhelsinkivuosiluokkaprimary",
      "vapaansivistystyonkoulutus:/vstosaamismerkki",
      "vapaansivistystyonkoulutus:/vstvapaatavoitteinenkoulutus",
    ),
    "SDG" -> (ammatillisetEiTutkintoonJohtavat ++ Set(
      "europeanschoolofhelsinki:/europeanschoolofhelsinkivuosiluokkanursery",
      "europeanschoolofhelsinki:/europeanschoolofhelsinkivuosiluokkaprimary",
      "internationalschool:/internationalschoolpypvuosiluokka",
      // Selvitettävä
      "ammatillinenkoulutus:/ammatillinentutkinto/ammatillisentutkinnonosa",
      "ammatillinenkoulutus:/ammatillinentutkintoosittainen/ammatillisentutkinnonosa",
      "europeanschoolofhelsinki:/europeanschoolofhelsinkivuosiluokkasecondaryupper/europeanschoolofhelsinkiosasuorituss6",
      "europeanschoolofhelsinki:/europeanschoolofhelsinkivuosiluokkasecondaryupper/europeanschoolofhelsinkiosasuorituss7",
      "ibtutkinto:/preiboppimaara/lukionmuuopinto",
      "ibtutkinto:/preiboppimaara/lukionoppiaine/lukionpaikallinenopintojakso",
      "lukiokoulutus:/lukionaineopinnot",
      "lukiokoulutus:/lukionoppiaineenoppimaara",
      "lukiokoulutus:/lukionoppimaara",
    )),
    "YTL" -> (ammatillisetEiTutkintoonJohtavat ++ Set(
      "ibtutkinto:/preiboppimaara",
      "internationalschool:/internationalschooldiplomavuosiluokka",
      "internationalschool:/internationalschoolmypvuosiluokka",
      "internationalschool:/internationalschoolpypvuosiluokka",
      // Selvitettävä
      "ammatillinenkoulutus:/ammatillinentutkintoosittainen",
    )),
    // Tietosisällön kuvaus luettelee opiskeluoikeuksittain vain oppimäärän ja tutkinnon suoritukset.
    "Migri" -> (ammatillisetEiTutkintoonJohtavat ++ Set(
      "aikuistenperusopetus:/aikuistenperusopetuksenoppimaaranalkuvaihe",
      "aikuistenperusopetus:/perusopetuksenoppiaineenoppimaara",
      "internationalschool:/internationalschoolmypvuosiluokka",
      "internationalschool:/internationalschoolpypvuosiluokka",
      "lukiokoulutus:/lukionaineopinnot",
      "lukiokoulutus:/lukionoppiaineenoppimaara",
      "perusopetus:/nuortenperusopetuksenoppiaineenoppimaara",
      // Luottamuksellinen tieto (@SensitiveData), eikä Migrillä ole siihen oikeutta.
      "perusopetus:/perusopetuksenoppimaara/perusopetuksentoimintaalue",
    )),
  )

  "Kumppanin skeemasta pois putoavat suoritukset on lueteltu" - {
    "Kela" in {
      verifyDroppedPaths[KelaOpiskeluoikeus]("Kela", Set(
        "aikuistenperusopetus", "ammatillinenkoulutus", "diatutkinto", "ebtutkinto", "esiopetus",
        "europeanschoolofhelsinki", "ibtutkinto", "internationalschool", "lukiokoulutus", "luva",
        "muukuinsaanneltykoulutus", "perusopetukseenvalmistavaopetus", "perusopetuksenlisaopetus", "perusopetus", "tuva",
        "vapaansivistystyonkoulutus"),
        KoskiSchema.lenientDeserializationWithIgnoringNonValidatingListItemsWithoutValidation)
    }
    "SDG" in {
      verifyDroppedPaths[SdgOpiskeluoikeus]("SDG", SdgSchema.schemassaTuetutOpiskeluoikeustyypit.toSet,
        KoskiSchema.lenientDeserializationWithIgnoringNonValidatingListItemsWithoutValidation)
    }
    "YTL" in {
      verifyDroppedPaths[YtlOpiskeluoikeus]("YTL", YtlSchema.schemassaTuetutOpiskeluoikeustyypit.toSet,
        KoskiSchema.lenientDeserializationWithIgnoringNonValidatingListItems)
    }
    "Migri" in {
      verifyDroppedPaths[MigriOpiskeluoikeus]("Migri", MigriSchema.returnedOpiskeluoikeustyypit.toSet,
        KoskiSchema.lenientDeserializationWithIgnoringNonValidatingListItemsWithoutValidation)
    }
  }

  // Virran ja YTR:n opiskeluoikeudet muunnetaan kumppanin skeemaan koodissa, ei lukemalla.
  private val convertedInCode = Set(OpiskeluoikeudenTyyppi.korkeakoulutus, OpiskeluoikeudenTyyppi.ylioppilastutkinto).map(_.koodiarvo)

  private def verifyDroppedPaths[T: TypeTag](kumppani: String, opiskeluoikeustyypit: Set[String], context: ExtractionContext): Unit = {
    val opiskeluoikeudet = for {
      example <- Examples.oppijaExamples
      oo <- example.data.opiskeluoikeudet
      if opiskeluoikeustyypit.contains(oo.tyyppi.koodiarvo) && !convertedInCode.contains(oo.tyyppi.koodiarvo)
    } yield example.name -> oo

    val readResults = opiskeluoikeudet.map { case (exampleName, oo) => (exampleName, oo, readAs[T](oo, context)) }
    withClue("Opiskeluoikeuden luku kumppanin skeemaan epäonnistui kokonaan:") {
      readResults.collect { case (exampleName, _, Left(error)) => s"$exampleName: $error" } shouldBe empty
    }

    val actual = readResults.collect { case (_, oo, Right(read)) =>
      findDropped(JsonSerializer.serializeWithRoot(oo), read, s"${oo.tyyppi.koodiarvo}:")
    }.flatten.toSet
    val expected = droppedPaths(kumppani)
    withClue(
      s"Uudet pois putoavat: ${formatPaths(actual -- expected)}\nEivät enää putoa: ${formatPaths(expected -- actual)}\n"
    ) {
      actual should equal(expected)
    }
  }

  private def formatPaths(paths: Set[String]): String = paths.toList.sorted.map(p => s"\"$p\"").mkString(", ")

  private def readAs[T: TypeTag](oo: Opiskeluoikeus, context: ExtractionContext): Either[String, JValue] =
    KoskiApplicationForTests.validatingAndResolvingExtractor.extract[T](context)(JsonSerializer.serializeWithRoot(oo))
      .left.map(_.toString)
      .map(read => JsonSerializer.serializeWithRoot(read))

  private def findDropped(koski: JValue, kumppani: JValue, path: String): List[String] =
    List("suoritukset", "osasuoritukset").flatMap { field =>
      (koski \ field, kumppani \ field) match {
        case (JArray(inKoski), JArray(inKumppani)) =>
          inKoski.foldLeft((inKumppani, List.empty[String])) { case ((remaining, dropped), suoritus) =>
            remaining.indexWhere(matches(suoritus)) match {
              case -1 => (remaining, dropped :+ s"$path/${tyyppi(suoritus)}")
              case i => (remaining.patch(i, Nil, 1), dropped ++ findDropped(suoritus, remaining(i), s"$path/${tyyppi(suoritus)}"))
            }
          }._2
        case _ => Nil
      }
    }

  // Kumppanin skeemassa koulutusmoduulia ei aina ole, joten tunnisteen täytyy täsmätä vain, jos se on.
  private def matches(koski: JValue)(kumppani: JValue): Boolean =
    tyyppi(kumppani) == tyyppi(koski) && (tunniste(kumppani).isEmpty || tunniste(kumppani) == tunniste(koski))

  private def tyyppi(suoritus: JValue): String = koodiarvo(suoritus \ "tyyppi")
  private def tunniste(suoritus: JValue): String = koodiarvo(suoritus \ "koulutusmoduuli" \ "tunniste")
  private def koodiarvo(koodi: JValue): String = koodi \ "koodiarvo" match {
    case JString(value) => value
    case _ => ""
  }
}
