package fi.oph.koski.luovutuspalvelu.sdg

import fi.oph.koski.schema
import fi.oph.koski.schema.annotation.{KoodistoUri}
import fi.oph.scalaschema.annotation.{Description, Discriminator, SkipSerialization, SyntheticProperty, Title}
import fi.oph.scalaschema.{ClassSchema, SchemaToJson}
import org.json4s.JValue

import java.time.LocalDate

object SdgSchema {
  lazy val schemaJson: JValue = {
    SchemaToJson.toJsonSchema(schema.KoskiSchema.createSchema(classOf[SdgOppija]).asInstanceOf[ClassSchema])
  }

  val schemassaTuetutOpiskeluoikeustyypit: List[String] = List(
    schema.OpiskeluoikeudenTyyppi.korkeakoulutus.koodiarvo,
    schema.OpiskeluoikeudenTyyppi.diatutkinto.koodiarvo,
    schema.OpiskeluoikeudenTyyppi.ebtutkinto.koodiarvo,
    schema.OpiskeluoikeudenTyyppi.ylioppilastutkinto.koodiarvo,
    schema.OpiskeluoikeudenTyyppi.ammatillinenkoulutus.koodiarvo,
    schema.OpiskeluoikeudenTyyppi.lukiokoulutus.koodiarvo,
    schema.OpiskeluoikeudenTyyppi.ibtutkinto.koodiarvo,
    schema.OpiskeluoikeudenTyyppi.europeanschoolofhelsinki.koodiarvo,
    schema.OpiskeluoikeudenTyyppi.internationalschool.koodiarvo,
  )
}

@Title("Oppija")
case class SdgOppija(
  henkilö: SdgHenkilo,
  opiskeluoikeudet: List[SdgOpiskeluoikeus],
  @Description("Opiskelijavalintatiedot. Palautetaan vain, kun kyselyparametri valintatiedot=true on annettu.")
  valintatiedot: Option[SdgValintatieto] = None
)

@Title("Henkilo")
case class SdgHenkilo(
  oid: String,
  hetu: Option[String],
  syntymäaika: Option[LocalDate],
  etunimet: String,
  sukunimi: String,
  kutsumanimi: String
)

object SdgHenkilo {
  def fromOppijaHenkilö(oppijaHenkilö: fi.oph.koski.henkilo.OppijaHenkilö) = SdgHenkilo(
    oid = oppijaHenkilö.oid,
    hetu = oppijaHenkilö.hetu,
    syntymäaika = oppijaHenkilö.syntymäaika,
    etunimet = oppijaHenkilö.etunimet,
    sukunimi = oppijaHenkilö.sukunimi,
    kutsumanimi = oppijaHenkilö.kutsumanimi
  )
}

trait SdgOpiskeluoikeus {
  def oppilaitos: Option[schema.Oppilaitos]
  def koulutustoimija: Option[schema.Koulutustoimija]
  def suoritukset: List[SdgSuoritus]

  @KoodistoUri("opiskeluoikeudentyyppi")
  @Discriminator
  def tyyppi: schema.Koodistokoodiviite

  def tila: SdgGenericOpiskeluoikeudenTila

  @SyntheticProperty
  def alkamispäivä: Option[LocalDate] = schema.Opiskeluoikeus.alkamispäivä(this.tyyppi.koodiarvo, this.tila.opiskeluoikeusjaksot.map(_.alku))

  @SyntheticProperty
  def päättymispäivä: Option[LocalDate] = schema.Opiskeluoikeus.päättymispäivä(this.tyyppi.koodiarvo, this.tila.opiskeluoikeusjaksot.map(j => (j.alku, j.tila.koodiarvo)))

  def withSuoritukset(suoritukset: List[SdgSuoritus]): SdgOpiskeluoikeus
}

trait SdgGenericOpiskeluoikeudenTila {
  def opiskeluoikeusjaksot: List[SdgGenericOpiskeluoikeusjakso]
}

trait SdgGenericOpiskeluoikeusjakso {
  def alku: LocalDate
  def tila: schema.Koodistokoodiviite
}

@Title("Opiskeluoikeusjakso")
case class SdgOpiskeluoikeusjakso(
  alku: LocalDate,
  @KoodistoUri("koskiopiskeluoikeudentila")
  tila: schema.Koodistokoodiviite
) extends SdgGenericOpiskeluoikeusjakso

@Title("Opiskeluoikeuden tila")
case class SdgOpiskeluoikeudenTila(
  opiskeluoikeusjaksot: List[SdgOpiskeluoikeusjakso]
) extends SdgGenericOpiskeluoikeudenTila

trait SdgSuoritus {
  def koulutusmoduuli: schema.Koulutusmoduuli

  @Discriminator
  def tyyppi: schema.Koodistokoodiviite

  def vahvistus: Option[SdgVahvistus]

  def toimipiste: Option[SdgToimipiste]

  def osasuoritukset: Option[List[SdgOsasuoritus]]

  def withOsasuoritukset(os: Option[List[SdgOsasuoritus]]): SdgSuoritus
}

trait SdgOsasuoritus

@Title("Opiskeluoikeuden lisätiedot")
trait SdgOpiskeluoikeudenLisätiedot

trait SdgSuorituksenKoulutusmoduuli {
  def tunniste: schema.Koodistokoodiviite
}

@Title("Vahvistus")
case class SdgVahvistus(päivä: LocalDate)

@Title("Toimipiste")
case class SdgToimipiste(
  oid: String,
  nimi: Option[schema.LocalizedString] = None,
  kotipaikka: Option[schema.Koodistokoodiviite] = None
)

trait SdgWithTunnustettuBoolean {
  @SkipSerialization
  def tunnustettu: Option[schema.OsaamisenTunnustaminen]

  @SyntheticProperty
  def tunnustettuBoolean: Boolean = tunnustettu.nonEmpty
}
