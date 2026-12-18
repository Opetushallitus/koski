package fi.oph.koski.luovutuspalvelu.sdg

import fi.oph.koski.schema
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri}
import fi.oph.scalaschema.annotation.{OnlyWhen, Title}

import java.time.LocalDate

@Title("IB-tutkinnon opiskeluoikeus")
case class SdgIBOpiskeluoikeus(
  oid: Option[String] = None,
  oppilaitos: Option[schema.Oppilaitos],
  koulutustoimija: Option[schema.Koulutustoimija] = None,
  tila: SdgOpiskeluoikeudenTila,
  suoritukset: List[SdgIBPäätasonSuoritus],
  @KoodistoKoodiarvo(schema.OpiskeluoikeudenTyyppi.ibtutkinto.koodiarvo)
  tyyppi: schema.Koodistokoodiviite,
) extends SdgOpiskeluoikeus {
  override def withSuoritukset(suoritukset: List[SdgSuoritus]): SdgIBOpiskeluoikeus =
    this.copy(
      suoritukset = suoritukset.collect { case s: SdgIBPäätasonSuoritus => s }
    )
}

trait SdgIBPäätasonSuoritus extends SdgSuoritus

@Title("IB tutkinnon suoritus")
case class SdgIBTutkinnonSuoritus(
  koulutusmoduuli: schema.IBTutkinto = schema.IBTutkinto(),
  toimipiste: Option[SdgToimipiste],
  vahvistus: Option[SdgVahvistus],
  suorituskieli: schema.Koodistokoodiviite,
  osasuoritukset: Option[List[SdgIBTutkinnonOppiaineenSuoritus]],
  theoryOfKnowledge: Option[schema.IBTheoryOfKnowledgeSuoritus],
  extendedEssay: Option[schema.IBExtendedEssaySuoritus],
  creativityActionService: Option[schema.IBCASSuoritus],
  @KoodistoKoodiarvo("ibtutkinto")
  tyyppi: schema.Koodistokoodiviite,
) extends SdgIBPäätasonSuoritus {
  override def withOsasuoritukset(os: Option[List[SdgOsasuoritus]]): SdgIBTutkinnonSuoritus =
    this.copy(
      osasuoritukset = os.map(_.collect{
        case s: SdgIBTutkinnonOppiaineenSuoritus => s
      })
    )
}

trait SdgIBTutkinnonOppiaineenSuoritus extends SdgOsasuoritus

@Title("IB-oppiaineen suoritus")
case class SdgIBOppiaineenSuoritus(
  koulutusmoduuli: schema.IBAineRyhmäOppiaine,
  arviointi: Option[List[SdgLukionArviointi]] = None, // TODO: predicted ja effort pois
  predictedArviointi: Option[List[schema.IBOppiaineenPredictedArviointi]],
  suorituskieli: Option[schema.Koodistokoodiviite] = None,
  @Title("Kurssit")
  osasuoritukset: Option[List[SdgIBKurssinSuoritus]],
  @KoodistoKoodiarvo("iboppiaine")
  tyyppi: schema.Koodistokoodiviite
) extends SdgIBTutkinnonOppiaineenSuoritus

@Title("IB kurssin suoritus")
case class SdgIBKurssinSuoritus(
  koulutusmoduuli: schema.IBKurssi,
  arviointi: Option[List[SdgLukionArviointi]] = None,
  suorituskieli: Option[schema.Koodistokoodiviite] = None,
  @KoodistoKoodiarvo("ibkurssi")
  tyyppi: schema.Koodistokoodiviite
)

@Title("IB-lukion DP Core -suoritus")
case class SdgIBDPCoreSuoritus(
  koulutusmoduuli: schema.IBDPCoreOppiaine,
  arviointi: Option[List[SdgLukionArviointi]] = None, // TODO: predicted ja effort pois
  suorituskieli: Option[schema.Koodistokoodiviite] = None,
  osasuoritukset: Option[List[SdgIBCoreKurssinSuoritus]] = None,
  @KoodistoKoodiarvo("ibcore")
  tyyppi: schema.Koodistokoodiviite
) extends SdgIBTutkinnonOppiaineenSuoritus

@Title("IB Core kurssin suoritus")
case class SdgIBCoreKurssinSuoritus(
  koulutusmoduuli: schema.IBCoreKurssi,
  arviointi: Option[List[SdgLukionArviointi]] = None,
  suorituskieli: Option[schema.Koodistokoodiviite] = None,
  @KoodistoKoodiarvo("ibcorekurssi")
  tyyppi: schema.Koodistokoodiviite
)

@Title("Pre IB suoritus 2015")
case class SdgPreIBSuoritus2015(
  @Title("Koulutus")
  koulutusmoduuli: schema.PreIBKoulutusmoduuli2015,
  toimipiste: Option[SdgToimipiste],
  vahvistus: Option[SdgVahvistus],
  suorituskieli: schema.Koodistokoodiviite,
  osasuoritukset: Option[List[SdgPreIBSuorituksenOsasuoritus2015]],
  @KoodistoKoodiarvo("preiboppimaara")
  tyyppi: schema.Koodistokoodiviite
) extends SdgIBPäätasonSuoritus {
  override def withOsasuoritukset(os: Option[List[SdgOsasuoritus]]): SdgPreIBSuoritus2015 =
    this.copy(
      osasuoritukset = os.map(_.collect{
        case s: SdgPreIBSuorituksenOsasuoritus2015 => s
      })
    )
}

trait SdgPreIBSuorituksenOsasuoritus2015 extends SdgOsasuoritus

@Title("Pre IB oppiaineen suoritus 2015")
case class SdgPreIBOppiaineenSuoritus2015(
  @Title("Oppiaine")
  koulutusmoduuli: schema.PreIBOppiaine2015,
  arviointi: Option[List[SdgLukionArviointi]] = None,
  suorituskieli: Option[schema.Koodistokoodiviite] = None,
  @Title("Kurssit")
  osasuoritukset: Option[List[SdgPreIBKurssinSuoritus2015]],
  @KoodistoKoodiarvo("preiboppiaine")
  tyyppi: schema.Koodistokoodiviite
) extends SdgPreIBSuorituksenOsasuoritus2015

@Title("Pre IB kurssin suoritus 2015")
case class SdgPreIBKurssinSuoritus2015(
  koulutusmoduuli: schema.PreIBKurssi2015,
  arviointi: Option[List[SdgLukionArviointi]] = None,
  suorituskieli: Option[schema.Koodistokoodiviite] = None,
  @KoodistoKoodiarvo("preibkurssi")
  tyyppi: schema.Koodistokoodiviite
) extends SdgPreIBSuorituksenOsasuoritus2015

@Title("Pre IB suoritus 2019")
@OnlyWhen("koulutusmoduuli/tunniste/koodiarvo", "preiboppimaara2019")
case class SdgPreIBSuoritus2019(
  @Title("Koulutus")
  koulutusmoduuli: schema.PreIBKoulutusmoduuli2019,
  toimipiste: Option[SdgToimipiste],
  vahvistus: Option[SdgVahvistus],
  suorituskieli: schema.Koodistokoodiviite,
  omanÄidinkielenOpinnot: Option[SdgLukionOmanÄidinkielenOpinnot] = None,
  puhviKoe: Option[SdgLukionArviointi],
  suullisenKielitaidonKokeet: Option[List[SdgSuullisenKielitaidonKoe2019]] = None,
  osasuoritukset: Option[List[SdgPreIBSuorituksenOsasuoritus2019]],
  @KoodistoKoodiarvo("preiboppimaara")
  tyyppi: schema.Koodistokoodiviite,
)  extends SdgIBPäätasonSuoritus {
  override def withOsasuoritukset(os: Option[List[SdgOsasuoritus]]): SdgPreIBSuoritus2019 =
    this.copy(
      osasuoritukset = os.map(_.collect{
        case s: SdgPreIBSuorituksenOsasuoritus2019 => s
      })
    )
}

@Title("Lukion oman äidinkielen opinnot")
case class SdgLukionOmanÄidinkielenOpinnot(
  arvosana: schema.Koodistokoodiviite,
  arviointipäivä: Option[LocalDate],
  kieli: schema.Koodistokoodiviite,
  laajuus: schema.LaajuusOpintopisteissä,
  osasuoritukset: Option[List[SdgLukionOmanÄidinkielenOpintojenOsasuoritus]],
)

@Title("Lukion oman äidinkielen opintojen osasuoritus")
case class SdgLukionOmanÄidinkielenOpintojenOsasuoritus (
  tyyppi: schema.Koodistokoodiviite,
  @Title("Kurssi")
  koulutusmoduuli: schema.LukionOmanÄidinkielenOpinto,
  @KoodistoUri("kieli")
  suorituskieli: Option[schema.Koodistokoodiviite],
  arviointi: Option[List[SdgLukionArviointi]],
  tunnustettu: Option[schema.OsaamisenTunnustaminen]
) extends SdgWithTunnustettuBoolean

@Title("Suullisen kielitaidon koe 2019")
case class SdgSuullisenKielitaidonKoe2019(
  @KoodistoUri("kielivalikoima")
  kieli: schema.Koodistokoodiviite,
  arvosana: schema.Koodistokoodiviite,
  @KoodistoUri("arviointiasteikkokehittyvankielitaidontasot")
  taitotaso: schema.Koodistokoodiviite,
  päivä: LocalDate
)

trait SdgPreIBSuorituksenOsasuoritus2019 extends SdgOsasuoritus

@Title("Lukion oppiaineen Pre IB suoritus 2019")
case class SdgLukionOppiaineenPreIBSuoritus2019(
  @Title("Oppiaine")
  koulutusmoduuli: schema.PreIBLukionOppiaine2019,
  arviointi: Option[List[SdgLukionArviointi]] = None,
  suoritettuErityisenäTutkintona: Boolean = false,
  suorituskieli: Option[schema.Koodistokoodiviite] = None,
  osasuoritukset: Option[List[SdgPreIBLukioOpintojenOsasuoritus]],
  @KoodistoKoodiarvo("lukionoppiaine")
  tyyppi: schema.Koodistokoodiviite
) extends SdgPreIBSuorituksenOsasuoritus2019

@Title("Muiden lukio opintojen Pre IB suoritus 2019")
case class SdgMuidenLukioOpintojenPreIBSuoritus2019(
  @Title("Oppiaine")
  koulutusmoduuli: schema.PreIBMuutSuorituksetTaiVastaavat2019,
  osasuoritukset: Option[List[SdgMuidenLukioOpintojenOsasuoritus2019]],
  @KoodistoKoodiarvo("lukionmuuopinto")
  tyyppi: schema.Koodistokoodiviite
) extends SdgPreIBSuorituksenOsasuoritus2019

trait SdgPreIBLukioOpintojenOsasuoritus extends SdgWithTunnustettuBoolean
trait SdgPreIBMuidenLukioOpintojenOsasuoritus2019 extends SdgWithTunnustettuBoolean

@Title("Pre IB lukion moduulin suoritus oppiaineissa 2019")
@OnlyWhen("../../tyyppi/koodiarvo", "lukionoppiaine")
case class SdgPreIBLukionModuulinSuoritusOppiaineissa2019(
  @Title("SdgOsasuoritus")
  koulutusmoduuli: schema.PreIBLukionModuuliOppiaineissa2019,
  arviointi: Option[List[SdgLukionArviointi]],
  suorituskieli: Option[schema.Koodistokoodiviite],
  tyyppi: schema.Koodistokoodiviite,
  tunnustettu: Option[schema.OsaamisenTunnustaminen]
) extends SdgPreIBLukioOpintojenOsasuoritus

@Title("Pre IB lukion paikallisen opintojakson suoritus 2019")
case class SdgPreIBLukionPaikallisenOpintojaksonSuoritus2019(
  koulutusmoduuli: schema.PreIBPaikallinenOpintojakso2019,
  arviointi: Option[List[SdgLukionArviointi]] = None,
  suorituskieli: Option[schema.Koodistokoodiviite] = None,
  @KoodistoKoodiarvo("lukionpaikallinenopintojakso")
  tyyppi: schema.Koodistokoodiviite,
  tunnustettu: Option[schema.OsaamisenTunnustaminen]
) extends SdgPreIBLukioOpintojenOsasuoritus
  with SdgPreIBMuidenLukioOpintojenOsasuoritus2019

@Title("Pre IB lukion moduulin suoritus muissa opinnoissa 2019")
@OnlyWhen("../../tyyppi/koodiarvo", "lukionmuuopinto")
case class SdgPreIBLukionModuulinSuoritusMuissaOpinnoissa2019(
  koulutusmoduuli: schema.PreIBLukionModuuliMuissaOpinnoissa2019,
  arviointi: Option[List[SdgLukionArviointi]] = None,
  suorituskieli: Option[schema.Koodistokoodiviite] = None,
  tyyppi: schema.Koodistokoodiviite,
  tunnustettu: Option[schema.OsaamisenTunnustaminen]
) extends SdgPreIBMuidenLukioOpintojenOsasuoritus2019
