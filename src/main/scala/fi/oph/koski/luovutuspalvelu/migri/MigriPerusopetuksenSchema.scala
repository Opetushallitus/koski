package fi.oph.koski.luovutuspalvelu.migri

import fi.oph.koski.koskiuser.Rooli
import java.time.{LocalDate, LocalDateTime}
import fi.oph.koski.schema._
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri, SensitiveData}
import fi.oph.scalaschema.annotation.Discriminator

case class MigriPerusopetuksenOpiskeluoikeus(
  oid: Option[String],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[MigriOppilaitos],
  tila: MigriOpiskeluoikeudenTila,
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
  @Discriminator
  @KoodistoUri("opiskeluoikeudentyyppi")
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.perusopetus.koodiarvo)
  tyyppi: Koodistokoodiviite,
  lisätiedot: Option[MigriPerusopetuksenOpiskeluoikeudenLisätiedot],
  suoritukset: List[MigriPerusopetuksenSuoritus],
) extends MigriOpiskeluoikeus

case class MigriPerusopetuksenOpiskeluoikeudenLisätiedot(
  majoitusetu: Option[Aikajakso],
  @SensitiveData(Set(Rooli.MIGRI))
  sisäoppilaitosmainenMajoitus: Option[List[Aikajakso]],
)

case class MigriPerusopetuksenSuoritus(
  koulutusmoduuli: MigriPerusopetuksenSuorituksenKoulutusmoduuli,
  vahvistus: Option[MigriVahvistus],
  suoritustapa: Option[Koodistokoodiviite],
  suorituskieli: Option[Koodistokoodiviite],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("perusopetuksenoppimaara")
  @KoodistoKoodiarvo("perusopetuksenvuosiluokka")
  tyyppi: Koodistokoodiviite,
  alkamispäivä: Option[LocalDate],
  luokka: Option[String],
  osasuoritukset: Option[List[MigriPerusopetuksenOsasuoritus]],
) extends MigriSuoritus

case class MigriPerusopetuksenSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriPerusopetuksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  kieli: Option[Koodistokoodiviite],
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriPerusopetuksenOsasuoritus(
  koulutusmoduuli: MigriPerusopetuksenOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("perusopetuksenoppiaine")
  tyyppi: Koodistokoodiviite,
) extends MigriOsasuoritus
