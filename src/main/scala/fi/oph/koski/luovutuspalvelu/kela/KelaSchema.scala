package fi.oph.koski.luovutuspalvelu.kela

import fi.oph.koski.koskiuser.Rooli
import fi.oph.koski.henkilo.OppijaHenkilö
import fi.oph.koski.schema
import fi.oph.koski.schema.annotation.{Deprecated, KoodistoUri, SensitiveData, UnitOfMeasure}
import fi.oph.scalaschema.annotation.{Discriminator, ReadFlattened, SyntheticProperty, Title}
import fi.oph.scalaschema.{ClassSchema, SchemaToJson}
import org.json4s.JValue

import java.time.{LocalDate, LocalDateTime}

object KelaSchema {
  lazy val schemaJson: JValue =
    SchemaToJson.toJsonSchema(schema.KoskiSchema.createSchema(classOf[KelaOppija]).asInstanceOf[ClassSchema])
}

case class KelaOppija(
  henkilö: KelaHenkilo,
  opiskeluoikeudet: List[KelaOpiskeluoikeus]
)

case class KelaHenkilo(
  oid: String,
  hetu: Option[String],
  syntymäaika: Option[LocalDate],
  etunimet: String,
  sukunimi: String,
  kutsumanimi: String
)
object KelaHenkilo {
  def fromOppijaHenkilö(oppijaHenkilö: OppijaHenkilö) = KelaHenkilo(
    oid = oppijaHenkilö.oid,
    hetu = oppijaHenkilö.hetu,
    syntymäaika = oppijaHenkilö.syntymäaika,
    etunimet = oppijaHenkilö.etunimet,
    sukunimi = oppijaHenkilö.sukunimi,
    kutsumanimi = oppijaHenkilö.kutsumanimi
  )
}

trait KelaOpiskeluoikeus {
  def oid: Option[String]
  def versionumero: Option[Int]
  def aikaleima: Option[LocalDateTime]
  def oppilaitos: Option[KelaOppilaitos]
  def koulutustoimija: Option[KelaKoulutustoimija]
  def sisältyyOpiskeluoikeuteen: Option[KelaSisältäväOpiskeluoikeus]
  def arvioituPäättymispäivä: Option[LocalDate]
  def tila: KelaOpiskeluoikeudenTilaTrait
  def suoritukset: List[KelaSuoritus]
  def lisätiedot: Option[KelaOpiskeluoikeudenLisätiedot]
  @KoodistoUri("opiskeluoikeudentyyppi")
  @Discriminator
  def tyyppi: schema.Koodistokoodiviite
  @SyntheticProperty
  def alkamispäivä: Option[LocalDate] = this.tila.opiskeluoikeusjaksot.headOption.map(_.alku)
  @SyntheticProperty
  def päättymispäivä: Option[LocalDate] = this.tila.opiskeluoikeusjaksot.lastOption.filter(_.opiskeluoikeusPäättynyt).map(_.alku)
  def organisaatioHistoria: Option[List[KelaOrganisaatioHistoria]]
  @Deprecated("Ei palauteta Kela-API:ssa. Kenttä on näkyvissä skeemassa vain teknisistä syistä.")
  def organisaatiohistoria: Option[List[KelaOrganisaatioHistoria]]

  def withCleanedData: KelaOpiskeluoikeus = this.withOrganisaatiohistoria.withHyväksyntämerkinnälläKorvattuArvosana

  protected def withOrganisaatiohistoria: KelaOpiskeluoikeus
  protected def withHyväksyntämerkinnälläKorvattuArvosana: KelaOpiskeluoikeus
}

case class KelaSisältäväOpiskeluoikeus(
  oid: String,
  oppilaitos: KelaOppilaitos
)

case class KelaOpiskeluoikeudenTila(
  opiskeluoikeusjaksot: List[KelaOpiskeluoikeusjakso]
) extends KelaOpiskeluoikeudenTilaTrait

case class KelaOpiskeluoikeudenTilaRahoitustiedoilla(
  opiskeluoikeusjaksot: List[KelaOpiskeluoikeusjaksoRahoituksella]
) extends KelaOpiskeluoikeudenTilaTrait

trait KelaOpiskeluoikeudenTilaTrait {
  def opiskeluoikeusjaksot: List[KelaOpiskeluoikeusjaksoTrait]
}

case class KelaOpiskeluoikeusjakso(
  alku: LocalDate,
  tila: KelaKoodistokoodiviite,
) extends KelaOpiskeluoikeusjaksoTrait

case class KelaOpiskeluoikeusjaksoRahoituksella(
  alku: LocalDate,
  tila: KelaKoodistokoodiviite,
  opintojenRahoitus: Option[KelaKoodistokoodiviite]
) extends KelaOpiskeluoikeusjaksoTrait

trait KelaOpiskeluoikeusjaksoTrait {
  def alku: LocalDate
  def tila: KelaKoodistokoodiviite
  def opiskeluoikeusPäättynyt = schema.Opiskeluoikeus.OpiskeluoikeudenPäättymistila.koski(tila.koodiarvo)
}

case class KelaOrganisaatioHistoria(
  muutospäivä: LocalDate,
  oppilaitos: Option[KelaOppilaitos],
  koulutustoimija: Option[KelaKoulutustoimija]
)

trait KelaOpiskeluoikeudenLisätiedot

trait KelaSuoritus{
  def osasuoritukset: Option[List[KelaOsasuoritus]]
  def koulutusmoduuli: KelaSuorituksenKoulutusmoduuli
  @Discriminator
  def tyyppi: schema.Koodistokoodiviite
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaSuoritus
}

trait KelaOsasuoritus{
  @Discriminator
  def tyyppi: schema.Koodistokoodiviite
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaOsasuoritus
}

trait KelaYksilöllistettyOppimäärä {
  def yksilöllistettyOppimäärä: Option[Boolean]
}

trait KelaSuorituksenKoulutusmoduuli

trait KelaOsasuorituksenKoulutusmoduuli

case class KelaKoodistokoodiviite(
  koodiarvo: String,
  nimi: Option[schema.LocalizedString],
  lyhytNimi: Option[schema.LocalizedString],
  koodistoUri: Option[String],
  koodistoVersio: Option[Int]
)

object KelaKoodistokoodiviite{
  def fromKoskiSchema(kv: schema.Koodistokoodiviite) = KelaKoodistokoodiviite(
    kv.koodiarvo,
    kv.nimi,
    kv.lyhytNimi,
    Some(kv.koodistoUri),
    kv.koodistoVersio
  )
}

case class KelaPaikallinenKoodiviite(
  koodiarvo: String,
  nimi: Option[schema.LocalizedString],
  koodistoUri: Option[String],
)

case class KelaUlkomaanjakso(
  alku: LocalDate,
  loppu: Option[LocalDate],
  maa: Option[KelaKoodistokoodiviite],
  kuvaus: Option[schema.LocalizedString]
)

case class KelaOsaamisenTunnustaminen(selite: schema.LocalizedString, rahoituksenPiirissä: Boolean)

case class KelaVahvistus(päivä: LocalDate)

trait KelaSisältääHyväksyntämerkinnälläKorvatunArvosanan {
  @Deprecated("Ei palauteta Kela-API:ssa. Kenttä on näkyvissä skeemassa vain teknisistä syistä.")
  def arvosana: Option[schema.Koodistokoodiviite]
  def hyväksytty: Option[Boolean]
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaSisältääHyväksyntämerkinnälläKorvatunArvosanan
}

@Title("Osasuorituksen arviointi")
trait KelaOsasuorituksenArviointi extends KelaSisältääHyväksyntämerkinnälläKorvatunArvosanan {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaOsasuorituksenArviointi
}

case class KelaYleissivistävänKoulutuksenArviointi(
  arvosana: Option[schema.Koodistokoodiviite],
  hyväksytty: Option[Boolean],
  päivä: Option[LocalDate]
) extends KelaOsasuorituksenArviointi {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaYleissivistävänKoulutuksenArviointi = copy(
    arvosana = None,
    hyväksytty = arvosana.map(schema.YleissivistävänKoulutuksenArviointi.hyväksytty)
  )
}

case class KelaOmanÄidinkielenOpinnot(
  arvosana: Option[schema.Koodistokoodiviite],
  arviointipäivä: Option[LocalDate],
  laajuus: Option[KelaLaajuus],
  hyväksytty: Option[Boolean],
) extends KelaSisältääHyväksyntämerkinnälläKorvatunArvosanan {
  override def withHyväksyntämerkinnälläKorvattuArvosana: KelaOmanÄidinkielenOpinnot = copy(
    arvosana = None,
    hyväksytty = arvosana.map(schema.YleissivistävänKoulutuksenArviointi.hyväksytty)
  )
}

case class KelaOppilaitos(
  oid: String,
  oppilaitosnumero: Option[KelaKoodistokoodiviite],
  nimi: Option[schema.LocalizedString],
  kotipaikka: Option[KelaKoodistokoodiviite]
)

case class KelaKoulutustoimija(
  oid: String,
  nimi: Option[schema.LocalizedString],
  yTunnus: Option[String],
  kotipaikka: Option[KelaKoodistokoodiviite]
)

case class KelaToimipiste(
  oid: String,
  nimi: Option[schema.LocalizedString],
  kotipaikka: Option[KelaKoodistokoodiviite]
)

case class KelaLaajuus(arvo: Double, yksikkö: KelaKoodistokoodiviite)

case class KelaAikajakso (
  alku: LocalDate,
  loppu: Option[LocalDate]
) {
  override def toString: String = s"$alku – ${loppu.getOrElse("")}"
}

case class KelaErityisenTuenPäätösPerusopetus(
  alku: Option[LocalDate],
  loppu: Option[LocalDate],
  opiskeleeToimintaAlueittain: Boolean = false
) extends KelaMahdollisestiAlkupäivällinenJakso

case class KelaErityisenTuenPäätösTuva (
  alku: Option[LocalDate],
  loppu: Option[LocalDate]
) extends KelaMahdollisestiAlkupäivällinenJakso

trait KelaMahdollisestiAlkupäivällinenJakso {
  def alku: Option[LocalDate]
  def loppu: Option[LocalDate]
  override def toString: String = s"${alku.getOrElse("")} – ${loppu.getOrElse("")}"
}

case class KelaOsaAikaisuusJakso(
  alku: LocalDate,
  loppu: Option[LocalDate],
  @UnitOfMeasure("%")
  osaAikaisuus: Int
) extends KelaJakso

case class KelaMaksuttomuus(
  alku: LocalDate,
  loppu: Option[LocalDate],
  maksuton: Boolean
) extends KelaJakso

case class KelaTehostetunTuenPäätös(
  alku: LocalDate,
  loppu: Option[LocalDate],
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  tukimuodot: Option[List[KelaKoodistokoodiviite]]
) extends KelaJakso

trait KelaJakso {
  def alku: LocalDate
  def loppu: Option[LocalDate]
  override def toString: String = s"$alku – ${loppu.getOrElse("")}"
}

case class KelaOikeuttaMaksuttomuuteenPidennetty(
  alku: LocalDate,
  loppu: LocalDate
) {
  override def toString: String = s"$alku – $loppu"
}

@ReadFlattened
case class KelaOsaamisalajakso(
  osaamisala: KelaKoodistokoodiviite,
  alku: Option[LocalDate],
  loppu: Option[LocalDate]
)

case class KelaOpiskeluvalmiuksiaTukevienOpintojenJakso(
  alku: LocalDate,
  loppu: LocalDate,
  kuvaus: schema.LocalizedString
)
