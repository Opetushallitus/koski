package fi.oph.koski.luovutuspalvelu.migri

import java.time.{LocalDate, LocalDateTime}
import fi.oph.koski.schema._
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri}
import fi.oph.scalaschema.annotation.Discriminator

case class MigriDIAOpiskeluoikeus(
  oid: Option[String],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[MigriOppilaitos],
  tila: MigriOpiskeluoikeudenTila,
  arvioituPäättymispäivä: Option[LocalDate],
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
  @Discriminator
  @KoodistoUri("opiskeluoikeudentyyppi")
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.diatutkinto.koodiarvo)
  tyyppi: Koodistokoodiviite,
  lisätiedot: Option[MigriDIAOpiskeluoikeudenLisätiedot],
  suoritukset: List[MigriDIASuoritus],
) extends MigriOpiskeluoikeus

case class MigriDIAOpiskeluoikeudenLisätiedot(
  ulkomaanjaksot: Option[List[Aikajakso]],
)

case class MigriDIASuoritus(
  koulutusmoduuli: MigriDIASuorituksenKoulutusmoduuli,
  vahvistus: Option[MigriVahvistus],
  suorituskieli: Option[Koodistokoodiviite],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("diavalmistavavaihe")
  @KoodistoKoodiarvo("diatutkintovaihe")
  tyyppi: Koodistokoodiviite,
  osasuoritukset: Option[List[MigriDIAOsasuoritus]],
) extends MigriSuoritus

case class MigriDIASuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriDIAOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  kieli: Option[Koodistokoodiviite],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriDIAOsasuorituksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriDIAOsasuoritus(
  koulutusmoduuli: MigriDIAOsasuorituksenKoulutusmoduuli,
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("diaoppiaine")
  tyyppi: Koodistokoodiviite,
  osasuoritukset: Option[List[MigriDIAOsasuorituksenOsasuoritus]],
) extends MigriOsasuoritus

case class MigriDIAOsasuorituksenOsasuoritus(
  koulutusmoduuli: MigriDIAOsasuorituksenOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("diaoppiaineentutkintovaiheenosasuorituksensuoritus")
  @KoodistoKoodiarvo("diaoppiaineenvalmistavanvaiheenlukukaudensuoritus")
  tyyppi: Koodistokoodiviite,
  tunnustettu: Option[MigriOsaamisenTunnustaminen],
) extends MigriOsasuorituksenOsasuoritus
