package fi.oph.koski.luovutuspalvelu.sdg

import fi.oph.koski.schema
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri}
import fi.oph.scalaschema.annotation.{NotWhen, OnlyWhen, SkipSerialization, Title}

import java.time.LocalDate

@Title("Lukion opiskeluoikeus")
case class SdgLukioOpiskeluoikeus(
  oid: Option[String] = None,
  oppilaitos: Option[schema.Oppilaitos],
  koulutustoimija: Option[schema.Koulutustoimija],
  tila: SdgOpiskeluoikeudenTila,
  suoritukset: List[SdgLukionPäätasonSuoritus],
  @KoodistoKoodiarvo(schema.OpiskeluoikeudenTyyppi.lukiokoulutus.koodiarvo)
  tyyppi: schema.Koodistokoodiviite,
  oppimääräSuoritettu: Option[Boolean] = None,
) extends SdgOpiskeluoikeus {
  override def withSuoritukset(suoritukset: List[SdgSuoritus]): SdgOpiskeluoikeus =
    this.copy(
      suoritukset = suoritukset.collect { case s: SdgLukionPäätasonSuoritus => s }
    )
}

trait SdgLukionPäätasonSuoritus extends SdgSuoritus

@Title("Lukion oppimäärän suoritus 2015")
@NotWhen("koulutusmoduuli/perusteenDiaarinumero", List("OPH-2263-2019", "OPH-2267-2019"))
case class SdgLukionOppimääränSuoritus2015(
  koulutusmoduuli: schema.LukionOppimäärä,
  @KoodistoUri("lukionoppimaara")
  @Title("Opetussuunnitelma")
  oppimäärä: schema.Koodistokoodiviite,
  toimipiste: Option[SdgToimipiste],
  vahvistus: Option[SdgVahvistus] = None,
  suorituskieli: schema.Koodistokoodiviite,
  omanÄidinkielenOpinnot: Option[SdgLukionOmanÄidinkielenOpinnot],
  @Title("Oppiaineet")
  osasuoritukset: Option[List[SdgLukionOppimääränOsasuoritus2015]],
  @KoodistoKoodiarvo("lukionoppimaara")
  tyyppi: schema.Koodistokoodiviite
) extends SdgLukionPäätasonSuoritus {
  override def withOsasuoritukset(os: Option[List[SdgOsasuoritus]]): SdgLukionOppimääränSuoritus2015 =
    this.copy(
      osasuoritukset = os.map(_.collect{
        case s: SdgLukionOppimääränOsasuoritus2015 => s
      })
    )
}

trait SdgLukionOppimääränOsasuoritus2015 extends SdgOsasuoritus

@Title("Lukion oppiaineen suoritus 2015")
case class SdgLukionOppiaineenSuoritus2015(
  koulutusmoduuli: schema.LukionOppiaine2015,
  arviointi: Option[List[SdgLukionArviointi]] = None,
  suorituskieli: Option[schema.Koodistokoodiviite],
  @Title("Kurssit")
  osasuoritukset: Option[List[SdgLukionOsasuoritus2015]],
  @KoodistoKoodiarvo("lukionoppiaine")
  tyyppi: schema.Koodistokoodiviite
) extends SdgLukionOppimääränOsasuoritus2015

@Title("Muiden lukio opintojen suoritus 2015")
case class SdgMuidenLukioOpintojenSuoritus2015(
  @KoodistoKoodiarvo("lukionmuuopinto")
  tyyppi: schema.Koodistokoodiviite,
  arviointi: Option[List[SdgLukionArviointi]] = None,
  koulutusmoduuli: schema.MuuLukioOpinto2015,
  @Title("Kurssit")
  osasuoritukset: Option[List[SdgLukionOsasuoritus2015]]
) extends SdgLukionOppimääränOsasuoritus2015

trait SdgLukionOsasuoritus2015 extends SdgWithTunnustettuBoolean

@Title("Lukion kurssin suoritus 2015")
case class SdgLukionKurssinSuoritus2015(
  koulutusmoduuli: schema.LukionKurssi2015,
  arviointi: Option[List[SdgLukionArviointi]] = None,
  suorituskieli: Option[schema.Koodistokoodiviite],
  @KoodistoKoodiarvo("lukionkurssi")
  tyyppi: schema.Koodistokoodiviite,
  suoritettuLukiodiplomina: Option[Boolean] = None,
  suoritettuSuullisenaKielikokeena: Option[Boolean] = None,
  tunnustettu: Option[schema.OsaamisenTunnustaminen]
) extends SdgLukionOsasuoritus2015

@Title("Lukion oppimäärän suoritus 2019")
@OnlyWhen("koulutusmoduuli/perusteenDiaarinumero", "OPH-2263-2019")
@OnlyWhen("koulutusmoduuli/perusteenDiaarinumero", "OPH-2267-2019")
case class SdgLukionOppimääränSuoritus2019(
  @Title("Koulutus")
  koulutusmoduuli: schema.LukionOppimäärä,
  oppimäärä: schema.Koodistokoodiviite,
  toimipiste: Option[SdgToimipiste],
  vahvistus: Option[SdgVahvistus],
  @Title("Opetuskieli")
  suorituskieli: schema.Koodistokoodiviite,
  @Title("Lukion oppimäärää täydentävät oman äidinkielen opinnot")
  omanÄidinkielenOpinnot: Option[schema.LukionOmanÄidinkielenOpinnot],
  puhviKoe: Option[SdgLukionArviointi],
  suullisenKielitaidonKokeet: Option[List[SdgSuullisenKielitaidonKoe2019]],
  lukiodiplomit2019: Option[List[SdgLukionArviointi]],
  osasuoritukset: Option[List[SdgLukionOppimääränOsasuoritus2019]],
  @KoodistoKoodiarvo("lukionoppimaara")
  tyyppi: schema.Koodistokoodiviite,
) extends SdgLukionPäätasonSuoritus {
  override def withOsasuoritukset(os: Option[List[SdgOsasuoritus]]): SdgLukionOppimääränSuoritus2019 =
    this.copy(
      osasuoritukset = os.map(_.collect{
        case s: SdgLukionOppimääränOsasuoritus2019 => s
      })
    )
}

trait SdgLukionOppimääränOsasuoritus2019 extends SdgOsasuoritus

@Title("Lukion oppiaineen suoritus 2019")
case class SdgLukionOppiaineenSuoritus2019(
  koulutusmoduuli: schema.LukionOppiaine2019,
  arviointi: Option[List[SdgLukionArviointi]],
  @SkipSerialization
  suoritettuErityisenäTutkintona: Option[Boolean] = None,
  suorituskieli: Option[schema.Koodistokoodiviite],
  osasuoritukset: Option[List[SdgLukionOppiaineenOsasuoritus2019]],
  @KoodistoKoodiarvo("lukionoppiaine")
  tyyppi: schema.Koodistokoodiviite
) extends SdgLukionOppimääränOsasuoritus2019

trait SdgLukionOppiaineenOsasuoritus2019 extends SdgWithTunnustettuBoolean

@Title("Muiden lukion opintojen suoritus 2019")
case class SdgMuidenLukioOpintojenSuoritus2019(
  @KoodistoKoodiarvo("lukionmuuopinto")
  tyyppi: schema.Koodistokoodiviite,
  koulutusmoduuli: schema.MuutSuorituksetTaiVastaavat2019,
  osasuoritukset: Option[List[SdgMuidenLukioOpintojenOsasuoritus2019]]
) extends SdgLukionOppimääränOsasuoritus2019

trait SdgMuidenLukioOpintojenOsasuoritus2019 extends SdgWithTunnustettuBoolean

@Title("Lukion moduulin suoritus oppiaineissa 2019")
@OnlyWhen("../../tyyppi/koodiarvo", "lukionoppiaine")
@OnlyWhen("../../tyyppi/koodiarvo", "luvalukionoppiaine2019")
case class SdgLukionModuulinSuoritusOppiaineissa2019(
  koulutusmoduuli: schema.LukionModuuliOppiaineissa2019,
  arviointi: Option[List[SdgLukionArviointi]],
  suorituskieli: Option[schema.Koodistokoodiviite],
  @KoodistoKoodiarvo("lukionvaltakunnallinenmoduuli")
  tyyppi: schema.Koodistokoodiviite,
  tunnustettu: Option[schema.OsaamisenTunnustaminen]
) extends SdgLukionOppiaineenOsasuoritus2019

@Title("Lukion moduulin suoritus muissa opinnoissa 2019")
case class SdgLukionModuulinSuoritusMuissaOpinnoissa2019(
  koulutusmoduuli: schema.LukionModuuliMuissaOpinnoissa2019,
  arviointi: Option[List[SdgLukionArviointi]],
  suorituskieli: Option[schema.Koodistokoodiviite],
  tyyppi: schema.Koodistokoodiviite,
  tunnustettu: Option[schema.OsaamisenTunnustaminen]
) extends SdgMuidenLukioOpintojenOsasuoritus2019

@Title("Lukion paikallisen opintojakson suoritus 2019")
case class SdgLukionPaikallisenOpintojaksonSuoritus2019(
  @Title("Paikallinen opintojakso")
  koulutusmoduuli: schema.LukionPaikallinenOpintojakso2019,
  arviointi: Option[List[SdgLukionArviointi]],
  suorituskieli: Option[schema.Koodistokoodiviite],
  @KoodistoKoodiarvo("lukionpaikallinenopintojakso")
  tyyppi: schema.Koodistokoodiviite,
  tunnustettu: Option[schema.OsaamisenTunnustaminen]
) extends SdgLukionOppiaineenOsasuoritus2019
  with SdgMuidenLukioOpintojenOsasuoritus2019

@Title("Lukion arviointi")
case class SdgLukionArviointi (
  arvosana: schema.Koodistokoodiviite,
  päivä: Option[LocalDate]
)
