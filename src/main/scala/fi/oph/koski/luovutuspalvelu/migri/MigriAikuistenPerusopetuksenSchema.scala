package fi.oph.koski.luovutuspalvelu.migri

import fi.oph.koski.koskiuser.Rooli
import java.time.{LocalDate, LocalDateTime}
import fi.oph.koski.schema._
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri, SensitiveData}
import fi.oph.scalaschema.annotation.Discriminator

case class MigriAikuistenPerusopetuksenOpiskeluoikeus(
  oid: Option[String],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[MigriOppilaitos],
  tila: MigriOpiskeluoikeudenTila,
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
  @Discriminator
  @KoodistoUri("opiskeluoikeudentyyppi")
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.aikuistenperusopetus.koodiarvo)
  tyyppi: Koodistokoodiviite,
  lisätiedot: Option[MigriAikuistenPerusopetuksenOpiskeluoikeudenLisätiedot],
  suoritukset: List[MigriAikuistenPerusopetuksenSuoritus],
) extends MigriOpiskeluoikeus

case class MigriAikuistenPerusopetuksenOpiskeluoikeudenLisätiedot(
  majoitusetu: Option[Aikajakso],
  @SensitiveData(Set(Rooli.MIGRI))
  sisäoppilaitosmainenMajoitus: Option[List[Aikajakso]],
)

case class MigriAikuistenPerusopetuksenSuoritus(
  koulutusmoduuli: MigriAikuistenPerusopetuksenSuorituksenKoulutusmoduuli,
  vahvistus: Option[MigriVahvistus],
  suoritustapa: Option[Koodistokoodiviite],
  suorituskieli: Option[Koodistokoodiviite],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("aikuistenperusopetuksenoppimaara")
  tyyppi: Koodistokoodiviite,
  osasuoritukset: Option[List[MigriAikuistenPerusopetuksenOsasuoritus]],
) extends MigriSuoritus

case class MigriAikuistenPerusopetuksenSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriAikuistenPerusopetuksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  kieli: Option[Koodistokoodiviite],
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriAikuistenPerusopetuksenOsasuorituksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriAikuistenPerusopetuksenOsasuoritus(
  koulutusmoduuli: MigriAikuistenPerusopetuksenOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("aikuistenperusopetuksenoppiaine")
  tyyppi: Koodistokoodiviite,
  osasuoritukset: Option[List[MigriAikuistenPerusopetuksenOsasuorituksenOsasuoritus]],
) extends MigriOsasuoritus

case class MigriAikuistenPerusopetuksenOsasuorituksenOsasuoritus(
  koulutusmoduuli: MigriAikuistenPerusopetuksenOsasuorituksenOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("aikuistenperusopetuksenkurssi")
  tyyppi: Koodistokoodiviite,
  tunnustettu: Option[MigriOsaamisenTunnustaminen],
) extends MigriOsasuorituksenOsasuoritus
