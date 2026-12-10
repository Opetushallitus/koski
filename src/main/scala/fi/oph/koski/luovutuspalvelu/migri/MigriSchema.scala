package fi.oph.koski.luovutuspalvelu.migri

import java.time.{LocalDate, LocalDateTime}
import fi.oph.koski.schema._
import fi.oph.koski.schema.annotation.KoodistoKoodiarvo
import fi.oph.scalaschema.annotation.{Description, Discriminator, SkipSerialization, SyntheticProperty}
import fi.oph.scalaschema.{ClassSchema, SchemaToJson}
import org.json4s.JValue

object MigriSchema {
  val palautettavatOpiskeluoikeustyypit: List[String] = List(
    OpiskeluoikeudenTyyppi.aikuistenperusopetus,
    OpiskeluoikeudenTyyppi.ammatillinenkoulutus,
    OpiskeluoikeudenTyyppi.diatutkinto,
    OpiskeluoikeudenTyyppi.ibtutkinto,
    OpiskeluoikeudenTyyppi.internationalschool,
    OpiskeluoikeudenTyyppi.korkeakoulutus,
    OpiskeluoikeudenTyyppi.lukiokoulutus,
    OpiskeluoikeudenTyyppi.perusopetus,
    OpiskeluoikeudenTyyppi.ylioppilastutkinto,
    // TODO: TOR-1685 Eurooppalainen koulu ja TOR-2052 EB-tutkinto: Pitää lisätä tietoluovutussopimuksiin ensin
  ).map(_.koodiarvo)

  lazy val schemaJson: JValue = SchemaToJson.toJsonSchema(KoskiSchema.createSchema(classOf[MigriOppija]).asInstanceOf[ClassSchema])
}

case class MigriOppija(
  henkilö: MigriHenkilo,
  opiskeluoikeudet: List[MigriOpiskeluoikeus],
  @Description("Yleisen kielitutkinnon opiskeluoikeudet. Palautetaan vain, kun kyselyparametri ykitiedot=true on annettu; tällöin opiskeluoikeudet-lista on tyhjä.")
  ykitiedot: Option[List[MigriYkiOpiskeluoikeus]] = None
)

case class MigriYkiOpiskeluoikeus(
  oid: Option[String],
  versionumero: Option[Int],
  oppilaitos: Option[Oppilaitos],
  koulutustoimija: Option[Koulutustoimija],
  tila: KielitutkinnonOpiskeluoikeudenTila,
  suoritukset: List[YleisenKielitutkinnonSuoritus],
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.kielitutkinto.koodiarvo)
  tyyppi: Koodistokoodiviite,
  aikaleima: Option[LocalDateTime],
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
)

case class MigriHenkilo(
  oid: String,
  hetu: Option[String],
  syntymäaika: Option[LocalDate],
  etunimet: String,
  sukunimi: String,
  kansalaisuus: Option[List[Koodistokoodiviite]]
)

trait MigriOpiskeluoikeus {
  def oid: Option[String]
  def oppilaitos: Option[MigriOppilaitos]
  def alkamispäivä: Option[LocalDate]
  def päättymispäivä: Option[LocalDate]
  def tyyppi: Koodistokoodiviite
  def suoritukset: List[MigriSuoritus]
}

case class MigriOpiskeluoikeudenTila(
  opiskeluoikeusjaksot: List[MigriOpiskeluoikeusJakso]
)

case class MigriOpiskeluoikeusJakso(
  alku: LocalDate,
  tila: Koodistokoodiviite
)

case class MigriOppilaitos(
  nimi: Option[LocalizedString]
)

trait MigriSuoritus {
  def koulutusmoduuli: MigriSuorituksenKoulutusmoduuli
  def vahvistus: Option[MigriVahvistus]
  def tyyppi: Koodistokoodiviite
  def osasuoritukset: Option[List[MigriOsasuoritus]]
}

trait MigriSuorituksenKoulutusmoduuli {
  def tunniste: MigriKoodiviite
  def nimi: LocalizedString
}

// Kosken koulutusmoduulin nimi lasketaan tunnisteesta eikä sitä tallenneta; Migri saa sen silti.
trait MigriNimiTunnisteesta {
  def tunniste: MigriKoodiviite
  @SyntheticProperty
  def nimi: LocalizedString = tunniste.nimiTaiKoodiarvo
}

trait MigriKoodiviite {
  def koodiarvo: String
  def nimiTaiKoodiarvo: LocalizedString
}

case class MigriKoodistokoodiviite(
  koodiarvo: String,
  nimi: Option[LocalizedString],
  lyhytNimi: Option[LocalizedString],
  @Discriminator
  koodistoUri: String,
  koodistoVersio: Option[Int]
) extends MigriKoodiviite {
  def nimiTaiKoodiarvo: LocalizedString = nimi.getOrElse(LocalizedString.unlocalized(koodiarvo))
}

case class MigriVahvistus(
  päivä: LocalDate
)

trait MigriOsasuorituksenKoulutusmoduuli {
  def tunniste: MigriKoodiviite
  def nimi: LocalizedString
}

trait MigriOsasuoritus {
  def koulutusmoduuli: MigriOsasuorituksenKoulutusmoduuli
  def tyyppi: Koodistokoodiviite
}

trait MigriOsasuorituksenOsasuoritus {
  def koulutusmoduuli: MigriOsasuorituksenKoulutusmoduuli
  def tyyppi: Koodistokoodiviite
}

case class MigriArviointi(
  arvosana: MigriKoodiviite,
  hyväksytty: Boolean,
  @SkipSerialization
  päivä: Option[LocalDate]
) {
  // Migri saa päivän nimellä arviointiPäivä.
  @SyntheticProperty
  def arviointiPäivä: Option[LocalDate] = päivä
}

case class MigriOsaamisenTunnustaminen(
  selite: LocalizedString
)
