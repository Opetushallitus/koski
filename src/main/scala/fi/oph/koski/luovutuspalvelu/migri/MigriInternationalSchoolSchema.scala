package fi.oph.koski.luovutuspalvelu.migri

import java.time.{LocalDate, LocalDateTime}
import fi.oph.koski.schema._
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri}
import fi.oph.scalaschema.annotation.Discriminator

case class MigriInternationalSchoolOpiskeluoikeus(
  oid: Option[String],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[MigriOppilaitos],
  tila: MigriOpiskeluoikeudenTila,
  arvioituPäättymispäivä: Option[LocalDate],
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
  @Discriminator
  @KoodistoUri("opiskeluoikeudentyyppi")
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.internationalschool.koodiarvo)
  tyyppi: Koodistokoodiviite,
  lisätiedot: Option[MigriInternationalSchoolOpiskeluoikeudenLisätiedot],
  suoritukset: List[MigriInternationalSchoolSuoritus],
) extends MigriOpiskeluoikeus

case class MigriInternationalSchoolOpiskeluoikeudenLisätiedot(
  ulkomaanjaksot: Option[List[Aikajakso]],
)

case class MigriInternationalSchoolSuoritus(
  koulutusmoduuli: MigriInternationalSchoolSuorituksenKoulutusmoduuli,
  vahvistus: Option[MigriVahvistus],
  suorituskieli: Option[Koodistokoodiviite],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("internationalschooldiplomavuosiluokka")
  tyyppi: Koodistokoodiviite,
  alkamispäivä: Option[LocalDate],
  osasuoritukset: Option[List[MigriInternationalSchoolOsasuoritus]],
) extends MigriSuoritus

case class MigriInternationalSchoolSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  diplomaType: Option[Koodistokoodiviite],
) extends MigriSuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriInternationalSchoolOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  kieli: Option[Koodistokoodiviite],
) extends MigriOsasuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriInternationalSchoolOsasuoritus(
  koulutusmoduuli: MigriInternationalSchoolOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("internationalschoolcorerequirements")
  @KoodistoKoodiarvo("internationalschooldiplomaoppiaine")
  tyyppi: Koodistokoodiviite,
) extends MigriOsasuoritus
