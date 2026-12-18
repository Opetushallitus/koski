package fi.oph.koski.luovutuspalvelu.kela

import fi.oph.koski.schema
import fi.oph.koski.schema.annotation.KoodistoKoodiarvo
import fi.oph.scalaschema.annotation.{Description, Title}

import java.time.{LocalDate, LocalDateTime}

@Title("IB-tutkinnon opiskeluoikeus")
@Description("IB-tutkinnon opiskeluoikeus")
case class KelaIBOpiskeluoikeus(
  oid: Option[String],
  versionumero: Option[Int],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[KelaOppilaitos],
  koulutustoimija: Option[KelaKoulutustoimija],
  sisältyyOpiskeluoikeuteen: Option[KelaSisältäväOpiskeluoikeus],
  arvioituPäättymispäivä: Option[LocalDate],
  tila: KelaOpiskeluoikeudenTilaRahoitustiedoilla,
  suoritukset: List[KelaIBPäätasonSuoritus],
  lisätiedot: Option[KelaLukionOpiskeluoikeudenLisätiedot],
  @KoodistoKoodiarvo(schema.OpiskeluoikeudenTyyppi.ibtutkinto.koodiarvo)
  tyyppi: schema.Koodistokoodiviite,
  organisaatioHistoria: Option[List[KelaOrganisaatioHistoria]],
  organisaatiohistoria: Option[List[KelaOrganisaatioHistoria]]
) extends KelaOpiskeluoikeus {
  override def alkamispäivä: Option[LocalDate] = super.alkamispäivä
  override def päättymispäivä: Option[LocalDate] = super.päättymispäivä
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaIBOpiskeluoikeus = copy(
    suoritukset = suoritukset.map(_.withHyväksyntämerkinnälläKorvattuArvosana)
  )
  override def withOrganisaatiohistoria: KelaOpiskeluoikeus = copy(
    organisaatioHistoria = organisaatiohistoria,
    organisaatiohistoria = None
  )
}

@Title("IB-lukion päätason suoritus")
case class KelaIBPäätasonSuoritus(
  koulutusmoduuli: KelaIBSuorituksenKoulutusmoduuli,
  toimipiste: Option[KelaToimipiste],
  vahvistus: Option[KelaVahvistus],
  osasuoritukset: Option[List[KelaIBOsasuoritus]],
  tyyppi: schema.Koodistokoodiviite,
  theoryOfKnowledge: Option[KelaIBTheoryOfKnowledgeSuoritus],
  extendedEssay: Option[KelaIBExtendedEssaySuoritus],
  creativityActionService: Option[KelaIBCASSuoritus],
  omanÄidinkielenOpinnot: Option[KelaLukionOmanÄidinkielenOpinnot],
  puhviKoe: Option[KelaPuhviKoe2019],
  suullisenKielitaidonKokeet: Option[List[KelaSuullisenKielitaidonKoe2019]],
) extends KelaSuoritus {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaIBPäätasonSuoritus = copy(
    osasuoritukset = osasuoritukset.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
    theoryOfKnowledge = theoryOfKnowledge.map(_.withHyväksyntämerkinnälläKorvattuArvosana),
    extendedEssay = extendedEssay.map(_.withHyväksyntämerkinnälläKorvattuArvosana),
    creativityActionService = creativityActionService.map(_.withHyväksyntämerkinnälläKorvattuArvosana),
    omanÄidinkielenOpinnot = omanÄidinkielenOpinnot.map(_.withHyväksyntämerkinnälläKorvattuArvosana),
    puhviKoe = puhviKoe.map(_.withHyväksyntämerkinnälläKorvattuArvosana),
    suullisenKielitaidonKokeet = suullisenKielitaidonKokeet.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana))
  )
}

trait KelaIBOsasuoritus extends KelaOsasuoritus {
  def koulutusmoduuli: KelaIBOsasuorituksenKoulutusmoduuli
  def arviointi: Option[List[KelaIBOsasuorituksenArviointi]]
  def osasuoritukset: Option[List[KelaIBKurssinSuoritus]]
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaIBOsasuoritus
}

@Title("IB-oppiaineen suoritus")
case class KelaIBOppiaineenSuoritus(
  koulutusmoduuli: KelaIBOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[KelaIBOsasuorituksenArviointi]],
  predictedArviointi: Option[List[KelaIBOsasuorituksenArviointi]],
  osasuoritukset: Option[List[KelaIBKurssinSuoritus]],
  @KoodistoKoodiarvo("iboppiaine")
  tyyppi: schema.Koodistokoodiviite,
) extends KelaIBOsasuoritus {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaIBOppiaineenSuoritus = copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
    predictedArviointi = predictedArviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
    osasuoritukset = osasuoritukset.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
  )
}

@Title("IB-lukion DP Core -suoritus")
case class KelaIBDPCoreSuoritus(
  koulutusmoduuli: KelaIBOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[KelaIBOsasuorituksenArviointi]],
  osasuoritukset: Option[List[KelaIBKurssinSuoritus]],
  @KoodistoKoodiarvo("ibcore")
  tyyppi: schema.Koodistokoodiviite,
) extends KelaIBOsasuoritus {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaIBDPCoreSuoritus = copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
    osasuoritukset = osasuoritukset.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
  )
}

@Title("Pre-IB muiden lukio-opintojen suoritus")
case class KelaPreIBMuidenLukioOpintojenSuoritus(
  koulutusmoduuli: KelaIBOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[KelaIBOsasuorituksenArviointi]],
  osasuoritukset: Option[List[KelaIBKurssinSuoritus]],
  @KoodistoKoodiarvo("lukionmuuopinto")
  tyyppi: schema.Koodistokoodiviite,
) extends KelaIBOsasuoritus {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaPreIBMuidenLukioOpintojenSuoritus = copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
    osasuoritukset = osasuoritukset.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
  )
}

@Title("Pre-IB oppiaineen suoritus")
case class KelaPreIBOppiaineenSuoritus(
  koulutusmoduuli: KelaIBOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[KelaIBOsasuorituksenArviointi]],
  osasuoritukset: Option[List[KelaIBKurssinSuoritus]],
  @KoodistoKoodiarvo("preiboppiaine")
  tyyppi: schema.Koodistokoodiviite,
) extends KelaIBOsasuoritus {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaPreIBOppiaineenSuoritus = copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
    osasuoritukset = osasuoritukset.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
  )
}

@Title("Pre-IB lukion oppiaineen suoritus")
case class KelaPreIBLukionOppiaineenSuoritus(
  koulutusmoduuli: KelaIBOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[KelaIBOsasuorituksenArviointi]],
  osasuoritukset: Option[List[KelaIBKurssinSuoritus]],
  @KoodistoKoodiarvo("lukionoppiaine")
  tyyppi: schema.Koodistokoodiviite,
) extends KelaIBOsasuoritus {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaPreIBLukionOppiaineenSuoritus = copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
    osasuoritukset = osasuoritukset.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
  )
}

@Title("Kurssin tai moduulin suoritus")
case class KelaIBKurssinSuoritus(
  koulutusmoduuli: KelaIBOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[KelaIBOsasuorituksenArviointi]] = None,
  tyyppi: schema.Koodistokoodiviite,
  tunnustettu: Option[KelaOsaamisenTunnustaminen],
  suoritettuLukiodiplomina: Option[Boolean],
  suoritettuSuullisenaKielikokeena: Option[Boolean]
) extends KelaOsasuoritus {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaIBKurssinSuoritus = copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana))
  )
}

case class KelaIBOsasuorituksenArviointi(
  arvosana: Option[schema.Koodistokoodiviite],
  hyväksytty: Option[Boolean],
  päivä: Option[LocalDate]
) extends KelaOsasuorituksenArviointi {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaIBOsasuorituksenArviointi = copy(
    arvosana = None,
    hyväksytty = arvosana.map(a => schema.IBArviointi.hyväksytty(a) && schema.CoreRequirementsArvionti.hyväksytty(a))
  )
}

case class KelaIBSuorituksenKoulutusmoduuli(
  tunniste: KelaKoodistokoodiviite,
  koulutustyyppi: Option[KelaKoodistokoodiviite],
  laajuus: Option[KelaLaajuus],
  pakollinen: Option[Boolean]
) extends KelaSuorituksenKoulutusmoduuli

case class KelaIBOsasuorituksenKoulutusmoduuli(
  tunniste: KelaKoodistokoodiviite,
  laajuus: Option[KelaLaajuus],
  pakollinen: Option[Boolean],
  kieli: Option[KelaKoodistokoodiviite],
  taso: Option[KelaKoodistokoodiviite],
  ryhmä: Option[KelaKoodistokoodiviite],
  kurssinTyyppi: Option[KelaKoodistokoodiviite],
  oppimäärä: Option[KelaKoodistokoodiviite],
  @Description("Vain extended essay")
  aine: Option[KelaIBAineRyhmäOppiaine],
) extends KelaOsasuorituksenKoulutusmoduuli

case class KelaIBTheoryOfKnowledgeSuoritus(
  koulutusmoduuli: KelaIBTheoryOfKnowledgeSuoritusKoulutusmoduuli,
  arviointi: Option[List[KelaIBOsasuorituksenArviointi]] = None,
  osasuoritukset: Option[List[KelaIBOppiaineenSuoritus]],
  tyyppi: KelaKoodistokoodiviite
) {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaIBTheoryOfKnowledgeSuoritus = copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
    osasuoritukset = osasuoritukset.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana))
  )
}

case class KelaIBTheoryOfKnowledgeSuoritusKoulutusmoduuli(
  tunniste: KelaKoodistokoodiviite,
  pakollinen: Boolean
)

case class KelaIBExtendedEssaySuoritus(
  koulutusmoduuli: KelaIBExtendedEssaySuoritusKoulutusmoduuli,
  arviointi: Option[List[KelaIBOsasuorituksenArviointi]] = None,
  tyyppi: KelaKoodistokoodiviite
) {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaIBExtendedEssaySuoritus = copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana))
  )
}

case class KelaIBExtendedEssaySuoritusKoulutusmoduuli(
  tunniste: KelaKoodistokoodiviite,
  aine: KelaIBAineRyhmäOppiaine,
  pakollinen: Boolean
)

case class KelaIBAineRyhmäOppiaine(
  tunniste: KelaKoodistokoodiviite,
  laajuus: Option[KelaLaajuus],
  pakollinen: Option[Boolean],
  kieli: Option[KelaKoodistokoodiviite],
  taso: Option[KelaKoodistokoodiviite],
  ryhmä: KelaKoodistokoodiviite,
) extends KelaOsasuorituksenKoulutusmoduuli

case class KelaIBCASSuoritus(
  koulutusmoduuli: KelaIBSuorituksenKoulutusmoduuli,
  arviointi: Option[List[KelaIBOsasuorituksenArviointi]] = None,
  tyyppi: KelaKoodistokoodiviite,
) {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaIBCASSuoritus = copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana))
  )
}
