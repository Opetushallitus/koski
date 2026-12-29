package fi.oph.koski.luovutuspalvelu

import fi.oph.koski.KoskiApplicationForTests
import fi.oph.koski.aktiivisetjapaattyneetopinnot.AktiivisetJaPäättyneetOpinnotOppijaLaajatHenkilötiedot
import fi.oph.koski.documentation.Examples
import fi.oph.koski.henkilo.KoskiSpecificMockOppijat
import fi.oph.koski.luovutuspalvelu.hsl.HslOpiskeluoikeus
import fi.oph.koski.luovutuspalvelu.kela.KelaOppija
import fi.oph.koski.luovutuspalvelu.migri.{ConvertMigriSchema, MigriSchema}
import fi.oph.koski.luovutuspalvelu.sdg.SdgSchema
import fi.oph.koski.luovutuspalvelu.suomifi.SuomiFiService
import fi.oph.koski.luovutuspalvelu.valvira.ValviraRepository
import fi.oph.koski.luovutuspalvelu.ytl.YtlSchema
import fi.oph.koski.omadataoauth2.{OmaDataOAuth2KaikkiOpiskeluoikeudet, OmaDataOAuth2KaikkiOpiskeluoikeudetJaValintatiedot}
import fi.oph.koski.schema.annotation.KoodistoKoodiarvo
import fi.oph.koski.schema.{KoskiSchema, Opiskeluoikeus}
import fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotSchema
import fi.oph.scalaschema._
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

// Pidetään luovutettavien opiskeluoikeustyyppien koodiarvot pinnattuna
class LuovutuspalveluOpiskeluoikeustyypitSpec extends AnyFreeSpec with Matchers {
  private val pinnatutOoKoodiarvot = Set(
    "ahvenanmaanammatillinenkoulutus", "ahvenanmaanperusopetus", "aikuistenperusopetus", "ammatillinenkoulutus",
    "diatutkinto", "ebtutkinto", "esiopetus", "europeanschoolofhelsinki", "ibdiplomaibo", "ibtutkinto",
    "internationalschool", "kielitutkinto", "korkeakoulutus", "lukiokoulutus", "luva", "muukuinsaanneltykoulutus",
    "perusopetukseenvalmistavaopetus", "perusopetuksenlisaopetus", "perusopetus", "taiteenperusopetus", "tuva",
    "vapaansivistystyonkoulutus", "ylioppilastutkinto",
  )

  // Koodistossa olevat tyypit, joita Koski ei vielä toteuta, joten niitä ei palauteta millekään kumppanille.
  // Kun tyyppi toteutetaan, siirrä se pinnattuihin ja päätä jokaisen kumppanin osalta, palautetaanko se.
  private val toteuttamattomatOoKoodiarvot = Set("ahvenanmaanlukiokoulutus", "ibdiploma")

  private val palautettavat: Map[String, Set[String]] = Map(
    // AppConfigin kela.eiPalautettavatOpiskeluoikeustyypit voi rajata ympäristökohtaisesti vielä tästä.
    "Kela" -> Set(
      "aikuistenperusopetus", "ammatillinenkoulutus", "diatutkinto", "ebtutkinto", "esiopetus",
      "europeanschoolofhelsinki", "ibtutkinto", "internationalschool", "korkeakoulutus", "lukiokoulutus", "luva",
      "muukuinsaanneltykoulutus", "perusopetukseenvalmistavaopetus", "perusopetuksenlisaopetus", "perusopetus", "tuva",
      "vapaansivistystyonkoulutus", "ylioppilastutkinto",
    ),
    "SDG" -> Set(
      "ammatillinenkoulutus", "diatutkinto", "ebtutkinto", "europeanschoolofhelsinki", "ibtutkinto",
      "internationalschool", "korkeakoulutus", "lukiokoulutus", "ylioppilastutkinto",
    ),
    "YTL" -> Set("ammatillinenkoulutus", "ibtutkinto", "internationalschool", "lukiokoulutus"),
    "Suomi.fi" -> Set(
      "aikuistenperusopetus", "ammatillinenkoulutus", "diatutkinto", "ebtutkinto", "esiopetus",
      "europeanschoolofhelsinki", "ibdiplomaibo", "ibtutkinto", "internationalschool", "korkeakoulutus",
      "lukiokoulutus", "luva", "perusopetukseenvalmistavaopetus", "perusopetuksenlisaopetus", "perusopetus", "tuva",
      "vapaansivistystyonkoulutus", "ylioppilastutkinto",
    ),
    "HSL" -> Set(
      "aikuistenperusopetus", "ammatillinenkoulutus", "diatutkinto", "ebtutkinto", "europeanschoolofhelsinki",
      "ibtutkinto", "internationalschool", "korkeakoulutus", "lukiokoulutus", "perusopetukseenvalmistavaopetus",
      "perusopetus", "tuva", "ylioppilastutkinto",
    ),
    // Kielitutkinnoista vain yleiset kielitutkinnot (YKI)
    "Migri" -> Set(
      "aikuistenperusopetus", "ammatillinenkoulutus", "diatutkinto", "ibtutkinto", "internationalschool",
      "kielitutkinto", "korkeakoulutus", "lukiokoulutus", "perusopetus", "ylioppilastutkinto",
    ),
    "Valvira" -> Set("ammatillinenkoulutus"),
    // OmaData OAuth2 on suostumusperustainen eikä viranomaisluovutus, mutta sen scopet rajaavat tyypit samoin.
    "OmaData OAuth2 SUORITETUT_TUTKINNOT" -> Set(
      "ammatillinenkoulutus", "diatutkinto", "ebtutkinto", "ibdiplomaibo", "korkeakoulutus", "ylioppilastutkinto",
    ),
    "OmaData OAuth2 AKTIIVISET_JA_PAATTYNEET_OPINNOT" -> Set(
      "aikuistenperusopetus", "ammatillinenkoulutus", "diatutkinto", "ebtutkinto", "europeanschoolofhelsinki",
      "ibdiplomaibo", "ibtutkinto", "internationalschool", "korkeakoulutus", "lukiokoulutus",
      "muukuinsaanneltykoulutus", "tuva", "vapaansivistystyonkoulutus", "ylioppilastutkinto",
    ),
    "OmaData OAuth2 KAIKKI_TIEDOT" -> pinnatutOoKoodiarvot,
    "OmaData OAuth2 KAIKKI_TIEDOT_JA_VALINTATIEDOT" -> pinnatutOoKoodiarvot,
  )

  "Kaikista koodiston opiskeluoikeustyypeistä on päätetty jokaisen kumppanin osalta" in {
    val koodisto = KoskiApplicationForTests.koodistoViitePalvelu
    val koodistoTyypit = koodisto.getKoodistoKoodiViitteet(koodisto.getLatestVersionRequired("opiskeluoikeudentyyppi"))
      .map(_.koodiarvo).toSet
    withClue("Uusi tai poistunut opiskeluoikeustyyppi: päätä jokaisen kumppanin osalta, palautetaanko se, ja päivitä tämä spec.") {
      koodistoTyypit should equal(pinnatutOoKoodiarvot ++ toteuttamattomatOoKoodiarvot)
    }
    palautettavat.values.flatten.toSet -- pinnatutOoKoodiarvot shouldBe empty
  }

  "Kumppanien koodi palauttaa päätetyt opiskeluoikeustyypit" - {
    "Kela" in {
      schemanOpiskeluoikeustyypit(classOf[KelaOppija]) should equal(palautettavat("Kela"))
    }
    "SDG" in {
      SdgSchema.schemassaTuetutOpiskeluoikeustyypit.toSet should equal(palautettavat("SDG"))
    }
    "YTL" in {
      YtlSchema.schemassaTuetutOpiskeluoikeustyypit.toSet should equal(palautettavat("YTL"))
    }
    "Suomi.fi" in {
      SuomiFiService.palautettavatOpiskeluoikeustyypit.map(_.koodiarvo) should equal(palautettavat("Suomi.fi"))
    }
    "HSL" in {
      ooKoodiarvotInExamples(HslOpiskeluoikeus(_).isDefined) should equal(palautettavat("HSL"))
    }
    "Valvira" in {
      ooKoodiarvotInExamples(_.suoritukset.exists(_.tyyppi.koodiarvo == ValviraRepository.suorituksenTyyppi)) should equal(palautettavat("Valvira"))
    }
    "Migri" in {
      val henkilö = KoskiApplicationForTests.henkilöRepository.oppijaHenkilöToTäydellisetHenkilötiedot(KoskiSpecificMockOppijat.ammattilainen)
      ooKoodiarvotInExamples(oo =>
        MigriSchema.palautettavatOpiskeluoikeustyypit.contains(oo.tyyppi.koodiarvo) || ConvertMigriSchema.convertYki(henkilö, List(oo)).isDefined
      ) should equal(palautettavat("Migri"))
    }
    "OmaData OAuth2 SUORITETUT_TUTKINNOT" in {
      SuoritetutTutkinnotSchema.schemassaTuetutOpiskeluoikeustyypit.toSet should equal(
        palautettavat("OmaData OAuth2 SUORITETUT_TUTKINNOT"))
    }
    "OmaData OAuth2 AKTIIVISET_JA_PAATTYNEET_OPINNOT" in {
      AktiivisetJaPäättyneetOpinnotOppijaLaajatHenkilötiedot.schemassaTuetutOpiskeluoikeustyypit.toSet should equal(
        palautettavat("OmaData OAuth2 AKTIIVISET_JA_PAATTYNEET_OPINNOT"))
    }
    "OmaData OAuth2 KAIKKI_TIEDOT" in {
      schemanOpiskeluoikeustyypit(classOf[OmaDataOAuth2KaikkiOpiskeluoikeudet]) should equal(
        palautettavat("OmaData OAuth2 KAIKKI_TIEDOT"))
    }
    "OmaData OAuth2 KAIKKI_TIEDOT_JA_VALINTATIEDOT" in {
      schemanOpiskeluoikeustyypit(classOf[OmaDataOAuth2KaikkiOpiskeluoikeudetJaValintatiedot]) should equal(
        palautettavat("OmaData OAuth2 KAIKKI_TIEDOT_JA_VALINTATIEDOT"))
    }
  }

  private def ooKoodiarvotInExamples(isReturned: Opiskeluoikeus => Boolean): Set[String] =
    Examples.oppijaExamples
      .flatMap(_.data.opiskeluoikeudet)
      .filter(isReturned)
      .map(_.tyyppi.koodiarvo)
      .toSet

  private def schemanOpiskeluoikeustyypit(oppijaClass: Class[_]): Set[String] = {
    def classSchemas(schema: Schema): List[ClassSchema] = schema match {
      case ListSchema(items) => classSchemas(items)
      case OptionalSchema(x) => classSchemas(x)
      case a: AnyOfSchema => a.alternatives.flatMap(classSchemas)
      case r: ClassRefSchema => classSchemas(KoskiSchema.createSchema(Class.forName(r.fullClassName)))
      case c: ClassSchema => List(c)
      case _ => Nil
    }
    val oppija = KoskiSchema.createSchema(oppijaClass).asInstanceOf[ClassSchema]
    classSchemas(oppija.properties.find(_.key == "opiskeluoikeudet").get.schema).flatMap { classSchema =>
      val tyypit = classSchema.properties.find(_.key == "tyyppi").toList.flatMap(_.metadata.collect { case KoodistoKoodiarvo(value) => value })
      withClue(s"${classSchema.fullClassName}: tyyppiä ei ole rajattu @KoodistoKoodiarvo-annotaatiolla") { tyypit should not be empty }
      tyypit
    }.toSet
  }
}
