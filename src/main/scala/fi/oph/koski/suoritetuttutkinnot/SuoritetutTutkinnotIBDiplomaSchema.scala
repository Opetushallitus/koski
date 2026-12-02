package fi.oph.koski.suoritetuttutkinnot

import fi.oph.koski.schema
import fi.oph.koski.schema.annotation.KoodistoKoodiarvo
import fi.oph.scalaschema.annotation.Title

@Title("IB Diploman (IBO) opiskeluoikeus")
case class SuoritetutTutkinnotIBDiplomaOpiskeluoikeus(
  oid: Option[String],
  versionumero: Option[Int],
  oppilaitos: Option[Oppilaitos],
  koulutustoimija: Option[Koulutustoimija],
  suoritukset: List[SuoritetutTutkinnotIBDiplomanSuoritus],
  @KoodistoKoodiarvo(schema.OpiskeluoikeudenTyyppi.ibdiplomaibo.koodiarvo)
  tyyppi: schema.Koodistokoodiviite,
) extends SuoritetutTutkinnotKoskeenTallennettavaOpiskeluoikeus {
  override def sisältyyOpiskeluoikeuteen: Option[SisältäväOpiskeluoikeus] = None

  override def withSuoritukset(suoritukset: List[Suoritus]): SuoritetutTutkinnotOpiskeluoikeus =
    this.copy(
      suoritukset = suoritukset.collect { case s : SuoritetutTutkinnotIBDiplomanSuoritus => s }
    )
  override def withoutSisältyyOpiskeluoikeuteen: SuoritetutTutkinnotOpiskeluoikeus = this
}

@Title("IB Diploman (IBO) suoritus")
case class SuoritetutTutkinnotIBDiplomanSuoritus(
  koulutusmoduuli: SuoritetutTutkinnotIBDiplomanKoulutusmoduuli,
  toimipiste: Option[Toimipiste],
  vahvistus: Option[Vahvistus],
  @KoodistoKoodiarvo("ibdiplomaibo")
  tyyppi: schema.Koodistokoodiviite,
) extends Suoritus

case class SuoritetutTutkinnotIBDiplomanKoulutusmoduuli(
  tunniste: SuoritetutTutkinnotKoodistokoodiviite,
  eurooppalainenTutkintojenViitekehysEQF: Option[schema.Koodistokoodiviite],
  kansallinenTutkintojenViitekehysNQF: Option[schema.Koodistokoodiviite]
) extends SuorituksenKoulutusmoduuli
