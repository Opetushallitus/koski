package fi.oph.koski.luovutuspalvelu.migri

import java.time.{LocalDate, LocalDateTime}
import fi.oph.koski.schema._
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri}
import fi.oph.scalaschema.annotation.Discriminator

case class MigriYlioppilastutkinnonOpiskeluoikeus(
  oid: Option[String],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[MigriOppilaitos],
  tila: MigriOpiskeluoikeudenTila,
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
  @Discriminator
  @KoodistoUri("opiskeluoikeudentyyppi")
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.ylioppilastutkinto.koodiarvo)
  tyyppi: Koodistokoodiviite,
  suoritukset: List[MigriYlioppilastutkinnonSuoritus],
) extends MigriOpiskeluoikeus

case class MigriYlioppilastutkinnonSuoritus(
  koulutusmoduuli: MigriYlioppilastutkinnonSuorituksenKoulutusmoduuli,
  vahvistus: Option[MigriVahvistus],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("ylioppilastutkinto")
  tyyppi: Koodistokoodiviite,
  pakollisetKokeetSuoritettu: Option[Boolean],
  osasuoritukset: Option[List[MigriYlioppilastutkinnonOsasuoritus]],
) extends MigriSuoritus

case class MigriYlioppilastutkinnonSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriYlioppilastutkinnonOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriOsasuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriYlioppilastutkinnonOsasuoritus(
  koulutusmoduuli: MigriYlioppilastutkinnonOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("ylioppilastutkinnonkoe")
  tyyppi: Koodistokoodiviite,
) extends MigriOsasuoritus
