package fi.oph.koski.luovutuspalvelu.sdg

import fi.oph.koski.organisaatio.OrganisaatioRepository
import fi.oph.koski.schema
import fi.oph.koski.schema.annotation.KoodistoKoodiarvo
import fi.oph.koski.ytr.YtrConversionUtils
import fi.oph.scalaschema.annotation.{Description, Title}

object SdgYlioppilastutkinnonOpiskeluoikeus {
  def fromKoskiSchema(organisaatioRepository: OrganisaatioRepository)(yo: schema.YlioppilastutkinnonOpiskeluoikeus): SdgOpiskeluoikeus = {
    SdgYlioppilastutkinnonOpiskeluoikeus(
      oid = yo.oid,
      oppilaitos = Some(YtrConversionUtils.ytlOppilaitos(organisaatioRepository)),
      koulutustoimija = yo.koulutustoimija.map(kt =>
        schema.Koulutustoimija(
          kt.oid,
          kt.nimi,
          kt.yTunnus,
          kt.kotipaikka
        )
      ),
      tila = SdgOpiskeluoikeudenTila(
        opiskeluoikeusjaksot = yo.tila.opiskeluoikeusjaksot.map(j => SdgOpiskeluoikeusjakso(
          tila = j.tila,
          alku = j.alku
        ))
      ),
      suoritukset = yo.suoritukset.map(s => SdgYlioppilastutkinnonSuoritus(
        s.koulutusmoduuli,
        Some(SdgToimipiste(
          s.toimipiste.oid,
          s.toimipiste.nimi,
          s.toimipiste.kotipaikka
        )),
        vahvistus = s.vahvistus.map(v => SdgVahvistus(v.päivä)),
        tyyppi = s.tyyppi,
        osasuoritukset = s.osasuoritukset.map(_.map(SdgYlioppilastutkinnonOsasuoritus.fromKoskiSchema)),
        koulusivistyskieli = s.koulusivistyskieli
      )),
      tyyppi = yo.tyyppi
    )
  }
}

@Title("Ylioppilastutkinnon opiskeluoikeus")
@Description("Ylioppilastutkinnon opiskeluoikeus")
case class SdgYlioppilastutkinnonOpiskeluoikeus(
  oid: Option[String],
  oppilaitos: Option[schema.Oppilaitos],
  koulutustoimija: Option[schema.Koulutustoimija],
  tila: SdgOpiskeluoikeudenTila,
  suoritukset: List[SdgYlioppilastutkinnonSuoritus],
  @KoodistoKoodiarvo(schema.OpiskeluoikeudenTyyppi.ylioppilastutkinto.koodiarvo)
  tyyppi: schema.Koodistokoodiviite,
  versionumero: Option[Int] = None
) extends SdgOpiskeluoikeus {
  override def withSuoritukset(suoritukset: List[SdgSuoritus]): SdgOpiskeluoikeus =
    this.copy(
      suoritukset = suoritukset.collect { case s: SdgYlioppilastutkinnonSuoritus => s }
    )
}

@Title("Ylioppilastutkinnon suoritus")
case class SdgYlioppilastutkinnonSuoritus(
  koulutusmoduuli: schema.Ylioppilastutkinto,
  toimipiste: Option[SdgToimipiste],
  vahvistus: Option[SdgVahvistus],
  tyyppi: schema.Koodistokoodiviite,
  koulusivistyskieli: Option[List[schema.Koodistokoodiviite]],
  osasuoritukset: Option[List[SdgYlioppilastutkinnonOsasuoritus]]
) extends SdgSuoritus {
  override def withOsasuoritukset(os: Option[List[SdgOsasuoritus]]): SdgYlioppilastutkinnonSuoritus =
    this.copy(osasuoritukset = os.map(_.collect {
      case s: SdgYlioppilastutkinnonOsasuoritus => s
    }))
}


@Title("Ylioppilastutkinnon koe")
case class SdgYlioppilastutkinnonOsasuoritus(
  koulutusmoduuli: schema.YlioppilasTutkinnonKoe,
  arviointi: Option[List[schema.YlioppilaskokeenArviointi]],
  tyyppi: schema.Koodistokoodiviite,
  tutkintokerta: schema.YlioppilastutkinnonTutkintokerta,
  suoritusMukanaTodistuksella: Option[Boolean]
) extends SdgOsasuoritus

object SdgYlioppilastutkinnonOsasuoritus {
  def fromKoskiSchema(k: schema.YlioppilastutkinnonKokeenSuoritus): SdgYlioppilastutkinnonOsasuoritus =
    SdgYlioppilastutkinnonOsasuoritus(
      koulutusmoduuli = k.koulutusmoduuli, arviointi = k.arviointi, tyyppi = k.tyyppi, tutkintokerta = k.tutkintokerta, suoritusMukanaTodistuksella = k.suoritusMukanaTodistuksella)
}

