package fi.oph.koski.luovutuspalvelu.kela

import fi.oph.koski.koskiuser.Rooli
import fi.oph.koski.schema
import fi.oph.koski.schema.OpiskeluoikeudenTyyppi
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, SensitiveData}
import fi.oph.scalaschema.annotation.{Description, Title}

import java.time.{LocalDate, LocalDateTime}

@Title("Perusopetuksen lisäopetuksen opiskeluoikeus")
@Description("Perusopetuksen lisäopetuksen opiskeluoikeus")
case class KelaPerusopetuksenLisäopetuksenOpiskeluoikeus(
  oid: Option[String],
  versionumero: Option[Int],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[KelaOppilaitos],
  koulutustoimija: Option[KelaKoulutustoimija],
  sisältyyOpiskeluoikeuteen: Option[KelaSisältäväOpiskeluoikeus],
  tila: KelaOpiskeluoikeudenTila,
  suoritukset: List[KelaPerusopetuksenLisäopetuksenPäätasonSuoritus],
  lisätiedot: Option[KelaPerusopetuksenLisäopetuksenOpiskeluoikeudenLisätiedot],
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.perusopetuksenlisaopetus.koodiarvo)
  tyyppi: schema.Koodistokoodiviite,
  organisaatioHistoria: Option[List[KelaOrganisaatioHistoria]],
  organisaatiohistoria: Option[List[KelaOrganisaatioHistoria]]
) extends KelaOpiskeluoikeus {
  override def alkamispäivä: Option[LocalDate] = super.alkamispäivä
  override def päättymispäivä: Option[LocalDate] = super.päättymispäivä
  override def arvioituPäättymispäivä = None
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaPerusopetuksenLisäopetuksenOpiskeluoikeus = copy(
    suoritukset = suoritukset.map(_.withHyväksyntämerkinnälläKorvattuArvosana)
  )
  override def withOrganisaatiohistoria: KelaOpiskeluoikeus = copy(
    organisaatioHistoria = organisaatiohistoria,
    organisaatiohistoria = None
  )
}

case class KelaPerusopetuksenLisäopetuksenOpiskeluoikeudenLisätiedot(
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  sisäoppilaitosmainenMajoitus: Option[List[KelaAikajakso]],
  ulkomaanjaksot: Option[List[KelaAikajakso]],
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  koulukoti: Option[List[KelaAikajakso]],
  majoitusetu: Option[KelaAikajakso],
  ulkomailla: Option[KelaAikajakso],
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  tehostetunTuenPäätös: Option[KelaTehostetunTuenPäätös],
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  tehostetunTuenPäätökset: Option[List[KelaTehostetunTuenPäätös]],
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  joustavaPerusopetus: Option[KelaAikajakso],
  maksuttomuus: Option[List[KelaMaksuttomuus]],
  oikeuttaMaksuttomuuteenPidennetty: Option[List[KelaOikeuttaMaksuttomuuteenPidennetty]]
) extends KelaOpiskeluoikeudenLisätiedot

@Title("Perusopetuksen lisäopetuksen suoritus")
case class KelaPerusopetuksenLisäopetuksenPäätasonSuoritus(
  koulutusmoduuli: KelaPerusopetuksenLisäopetuksenSuorituksenKoulutusmoduuli,
  toimipiste: Option[KelaToimipiste],
  vahvistus: Option[KelaVahvistus],
  osasuoritukset: Option[List[KelaPerusopetuksenLisäopetuksenOsasuoritus]],
  tyyppi: schema.Koodistokoodiviite,
) extends KelaSuoritus {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaPerusopetuksenLisäopetuksenPäätasonSuoritus = copy(
    osasuoritukset = osasuoritukset.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana))
  )
}

@Title("Perusopetuksen lisäopetuksen osasuoritus")
case class KelaPerusopetuksenLisäopetuksenOsasuoritus(
  koulutusmoduuli: KelaPerusopetuksenLisäopetuksenOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[KelaPerusopetuksenOsasuorituksenArviointi]],
  tyyppi: schema.Koodistokoodiviite,
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  yksilöllistettyOppimäärä: Option[Boolean]
) extends KelaOsasuoritus with KelaYksilöllistettyOppimäärä {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaPerusopetuksenLisäopetuksenOsasuoritus = copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana))
  )
}

case class KelaPerusopetuksenLisäopetuksenSuorituksenKoulutusmoduuli(
  tunniste: KelaKoodistokoodiviite,
  perusteenDiaarinumero: Option[String],
  koulutustyyppi: Option[KelaKoodistokoodiviite],
) extends KelaSuorituksenKoulutusmoduuli

case class KelaPerusopetuksenLisäopetuksenOsasuorituksenKoulutusmoduuli(
  tunniste: KelaKoodistokoodiviite,
  laajuus: Option[KelaLaajuus],
  pakollinen: Option[Boolean],
  kieli: Option[KelaKoodistokoodiviite],
) extends KelaOsasuorituksenKoulutusmoduuli
