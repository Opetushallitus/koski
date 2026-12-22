package fi.oph.koski.luovutuspalvelu.kela

import fi.oph.koski.schema.annotation.KoodistoKoodiarvo
import fi.oph.koski.schema
import fi.oph.scalaschema.annotation.{Description, Title}

import java.time.{LocalDate, LocalDateTime}

@Title("Muun kuin säännellyn koulutuksen opiskeluoikeus")
@Description("Muu kuin säännelty koulutus (MUKS)")
case class KelaMUKSOpiskeluoikeus(
  oid: Option[String],
  versionumero: Option[Int],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[KelaOppilaitos],
  koulutustoimija: Option[KelaKoulutustoimija],
  arvioituPäättymispäivä: Option[LocalDate],
  tila: KelaOpiskeluoikeudenTilaRahoitustiedoilla,
  suoritukset: List[KelaMUKSPäätasonSuoritus],
  @KoodistoKoodiarvo(schema.OpiskeluoikeudenTyyppi.muukuinsaanneltykoulutus.koodiarvo)
  tyyppi: schema.Koodistokoodiviite,
  organisaatioHistoria: Option[List[KelaOrganisaatioHistoria]],
  organisaatiohistoria: Option[List[KelaOrganisaatioHistoria]],
) extends KelaOpiskeluoikeus {
  override def alkamispäivä: Option[LocalDate] = super.alkamispäivä
  override def päättymispäivä: Option[LocalDate] = super.päättymispäivä
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaMUKSOpiskeluoikeus = copy(
    suoritukset = suoritukset.map(_.withHyväksyntämerkinnälläKorvattuArvosana)
  )
  override def withOrganisaatiohistoria: KelaMUKSOpiskeluoikeus = copy(
    organisaatioHistoria = organisaatiohistoria,
    organisaatiohistoria = None
  )
  override def sisältyyOpiskeluoikeuteen: Option[KelaSisältäväOpiskeluoikeus] = None

  override def lisätiedot: Option[KelaOpiskeluoikeudenLisätiedot] = None
}

@Title("Muun kuin säännellyn koulutuksen päätason suoritus")
case class KelaMUKSPäätasonSuoritus(
  koulutusmoduuli: KelaMUKSKoulutus,
  tyyppi: schema.Koodistokoodiviite,
  vahvistus: Option[KelaVahvistus],
  toimipiste: KelaToimipiste,
  osasuoritukset: Option[List[KelaMUKSOsasuoritus]],
  arviointi: Option[List[KelaMUKSArviointi]],
) extends KelaSuoritus  {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaMUKSPäätasonSuoritus = copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
    osasuoritukset = osasuoritukset.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
  )
}

@Title("Muun kuin säännellyn koulutuksen koulutusmoduuli")
case class KelaMUKSKoulutus(
  tunniste: KelaKoodistokoodiviite,
  koulutustyyppi: Option[KelaKoodistokoodiviite],
  laajuus: Option[KelaLaajuus],
  opintokokonaisuus: KelaKoodistokoodiviite,
) extends KelaSuorituksenKoulutusmoduuli

@Title("Muun kuin säännellyn koulutuksen osasuoritus")
case class KelaMUKSOsasuoritus(
  koulutusmoduuli: KelaMUKSOsasuorituksenKoulutusmoduuli,
  tyyppi: schema.Koodistokoodiviite,
  vahvistus: Option[KelaVahvistus],
  arviointi: Option[List[KelaMUKSArviointi]],
  osasuoritukset: Option[List[KelaMUKSOsasuoritus]],
) extends KelaOsasuoritus {
  override def withHyväksyntämerkinnälläKorvattuArvosana: KelaMUKSOsasuoritus = this.copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana))
  )
}

@Title("Muun kuin säännellyn koulutuksen osasuorituksen koulutusmoduuli")
case class KelaMUKSOsasuorituksenKoulutusmoduuli(
  tunniste: KelaPaikallinenKoodiviite,
  laajuus: KelaLaajuus,
) extends KelaSuorituksenKoulutusmoduuli

@Title("Muun kuin säännellyn koulutuksen arviointi")
case class KelaMUKSArviointi(
  arvosana: Option[schema.Koodistokoodiviite],
  päivä: Option[LocalDate],
  hyväksytty: Option[Boolean],
) extends KelaOsasuorituksenArviointi {
  override def withHyväksyntämerkinnälläKorvattuArvosana: KelaMUKSArviointi = copy(
    arvosana = None,
    hyväksytty = arvosana.map(schema.MuunKuinSäännellynKoulutuksenArviointi.hyväksytty)
  )
}
