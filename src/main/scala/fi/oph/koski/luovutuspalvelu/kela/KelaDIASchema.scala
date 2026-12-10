package fi.oph.koski.luovutuspalvelu.kela

import fi.oph.koski.schema
import fi.oph.koski.schema.OpiskeluoikeudenTyyppi
import fi.oph.koski.schema.annotation.KoodistoKoodiarvo
import fi.oph.koski.schema.annotation.Deprecated
import fi.oph.scalaschema.annotation.{Description, Title}

import java.time.{LocalDate, LocalDateTime}

@Title("DIA-tutkinnon opiskeluoikeus")
@Description("Deutsche Internationale Abitur -tutkinnon opiskeluoikeus")
case class KelaDIAOpiskeluoikeus(
  oid: Option[String],
  versionumero: Option[Int],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[KelaOppilaitos],
  koulutustoimija: Option[KelaKoulutustoimija],
  sisältyyOpiskeluoikeuteen: Option[KelaSisältäväOpiskeluoikeus],
  arvioituPäättymispäivä: Option[LocalDate],
  tila: KelaOpiskeluoikeudenTilaRahoitustiedoilla,
  suoritukset: List[KelaDIAPäätasonSuoritus],
  lisätiedot: Option[KelaDIAOpiskeluoikeudenLisätiedot],
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.diatutkinto.koodiarvo)
  tyyppi: schema.Koodistokoodiviite,
  organisaatioHistoria: Option[List[KelaOrganisaatioHistoria]],
  organisaatiohistoria: Option[List[KelaOrganisaatioHistoria]]
) extends KelaOpiskeluoikeus {
  override def alkamispäivä: Option[LocalDate] = super.alkamispäivä
  override def päättymispäivä: Option[LocalDate] = super.päättymispäivä

  override def withCleanedData: KelaDIAOpiskeluoikeus = {
    super.withCleanedData.asInstanceOf[KelaDIAOpiskeluoikeus].withSuorituksetVastaavuusKopioitu
  }

  private def withSuorituksetVastaavuusKopioitu: KelaDIAOpiskeluoikeus = copy(
    suoritukset = suoritukset.map(_.withOsasuorituksetVastaavuusKopioitu)
  )
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaDIAOpiskeluoikeus = copy(
    suoritukset = suoritukset.map(_.withHyväksyntämerkinnälläKorvattuArvosana)
  )
  override def withOrganisaatiohistoria: KelaOpiskeluoikeus = copy(
    organisaatioHistoria = organisaatiohistoria,
    organisaatiohistoria = None
  )
}

case class KelaDIAOpiskeluoikeudenLisätiedot(
  ulkomaanjaksot: Option[List[KelaUlkomaanjakso]],
  ulkomainenVaihtoopiskelija: Option[Boolean],
  maksuttomuus: Option[List[KelaMaksuttomuus]],
  oikeuttaMaksuttomuuteenPidennetty: Option[List[KelaOikeuttaMaksuttomuuteenPidennetty]]
) extends KelaOpiskeluoikeudenLisätiedot

@Title("DIA-tutkinnon suoritus")
case class KelaDIAPäätasonSuoritus(
  koulutusmoduuli: KelaDIASuorituksenKoulutusmoduuli,
  toimipiste: Option[KelaToimipiste],
  vahvistus: Option[KelaVahvistus],
  osasuoritukset: Option[List[KelaDIAOsasuoritus]],
  tyyppi: schema.Koodistokoodiviite,
) extends KelaSuoritus {
  def withOsasuorituksetVastaavuusKopioitu: KelaDIAPäätasonSuoritus = copy(
    osasuoritukset = osasuoritukset.map(os => os.map(_.withVastaavuusKopioitu))
  )
  def withHyväksyntämerkinnälläKorvattuArvosana = copy(
    osasuoritukset = osasuoritukset.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana))
  )
}

@Title("DIA-tutkinnon osasuoritus")
case class KelaDIAOsasuoritus(
  koulutusmoduuli: KelaDIAOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[KelaDIAOsasuorituksenArvionti]],
  osasuoritukset: Option[List[KelaDIAOsasuoritus]],
  tyyppi: schema.Koodistokoodiviite,
  vastaavuusTodistuksenTiedot: Option[KelaVastaavuusTodistuksenTiedot],
  @Deprecated("Ei palauteta Kela-API:ssa. Kenttä on näkyvissä skeemassa vain teknisistä syistä.")
  vastaavuustodistuksenTiedot: Option[KelaVastaavuusTodistuksenTiedot]
) extends KelaOsasuoritus {
  def withVastaavuusKopioitu: KelaDIAOsasuoritus = copy(
    vastaavuusTodistuksenTiedot = vastaavuustodistuksenTiedot,
    vastaavuustodistuksenTiedot = None
  )
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaDIAOsasuoritus = copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
    osasuoritukset = osasuoritukset.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana))
  )
}

case class KelaDIAOsasuorituksenArvionti(
  arvosana: Option[schema.Koodistokoodiviite],
  hyväksytty: Option[Boolean],
  päivä: Option[LocalDate]
) extends KelaOsasuorituksenArviointi {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaDIAOsasuorituksenArvionti = copy(
    arvosana = None,
    hyväksytty = Some(true)
  )
}

case class KelaDIASuorituksenKoulutusmoduuli(
  tunniste: KelaKoodistokoodiviite,
  koulutustyyppi: Option[KelaKoodistokoodiviite],
) extends KelaSuorituksenKoulutusmoduuli

case class KelaDIAOsasuorituksenKoulutusmoduuli(
  tunniste: KelaKoodistokoodiviite,
  laajuus: Option[KelaLaajuus],
  kieli: Option[KelaKoodistokoodiviite],
  osaAlue: Option[KelaKoodistokoodiviite],
  kurssinTyyppi: Option[KelaKoodistokoodiviite],
  oppimäärä: Option[KelaKoodistokoodiviite]
) extends KelaOsasuorituksenKoulutusmoduuli

case class KelaVastaavuusTodistuksenTiedot(
  lukioOpintojenLaajuus: KelaLaajuus
)
