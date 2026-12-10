package fi.oph.koski.luovutuspalvelu.migri

import fi.oph.koski.koskiuser.Rooli
import java.time.{LocalDate, LocalDateTime}
import fi.oph.koski.schema._
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri, SensitiveData}
import fi.oph.scalaschema.annotation.Discriminator

case class MigriLukionOpiskeluoikeus(
  oid: Option[String],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[MigriOppilaitos],
  tila: MigriOpiskeluoikeudenTila,
  arvioituPäättymispäivä: Option[LocalDate],
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
  @Discriminator
  @KoodistoUri("opiskeluoikeudentyyppi")
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.lukiokoulutus.koodiarvo)
  tyyppi: Koodistokoodiviite,
  lisätiedot: Option[MigriLukionOpiskeluoikeudenLisätiedot],
  suoritukset: List[MigriLukionSuoritus],
) extends MigriOpiskeluoikeus

case class MigriLukionOpiskeluoikeudenLisätiedot(
  @SensitiveData(Set(Rooli.MIGRI))
  sisäoppilaitosmainenMajoitus: Option[List[Aikajakso]],
  ulkomaanjaksot: Option[List[Aikajakso]],
)

case class MigriLukionSuoritus(
  koulutusmoduuli: MigriLukionSuorituksenKoulutusmoduuli,
  vahvistus: Option[MigriVahvistus],
  suorituskieli: Option[Koodistokoodiviite],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("lukionoppimaara")
  tyyppi: Koodistokoodiviite,
  oppimäärä: Option[Koodistokoodiviite],
  suoritettuErityisenäTutkintona: Option[Boolean],
  osasuoritukset: Option[List[MigriLukionOsasuoritus]],
) extends MigriSuoritus

case class MigriLukionSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriLukionOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  oppimäärä: Option[Koodistokoodiviite],
  kieli: Option[Koodistokoodiviite],
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriLukionOsasuorituksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriLukionOsasuoritus(
  koulutusmoduuli: MigriLukionOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("lukionmuuopinto")
  @KoodistoKoodiarvo("lukionoppiaine")
  tyyppi: Koodistokoodiviite,
  osasuoritukset: Option[List[MigriLukionOsasuorituksenOsasuoritus]],
  suoritettuErityisenäTutkintona: Option[Boolean],
) extends MigriOsasuoritus

case class MigriLukionOsasuorituksenOsasuoritus(
  koulutusmoduuli: MigriLukionOsasuorituksenOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("lukionkurssi")
  @KoodistoKoodiarvo("lukionpaikallinenopintojakso")
  @KoodistoKoodiarvo("lukionvaltakunnallinenmoduuli")
  tyyppi: Koodistokoodiviite,
  tunnustettu: Option[MigriOsaamisenTunnustaminen],
) extends MigriOsasuorituksenOsasuoritus
