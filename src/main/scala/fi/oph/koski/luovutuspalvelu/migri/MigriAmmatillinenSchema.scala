package fi.oph.koski.luovutuspalvelu.migri

import fi.oph.koski.koskiuser.Rooli
import java.time.{LocalDate, LocalDateTime}
import fi.oph.koski.schema._
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri, SensitiveData}
import fi.oph.scalaschema.annotation.{Discriminator, SkipSerialization, SyntheticProperty}

case class MigriAmmatillinenOpiskeluoikeus(
  oid: Option[String],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[MigriOppilaitos],
  tila: MigriAmmatillisenOpiskeluoikeudenTila,
  arvioituPäättymispäivä: Option[LocalDate],
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
  @Discriminator
  @KoodistoUri("opiskeluoikeudentyyppi")
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.ammatillinenkoulutus.koodiarvo)
  tyyppi: Koodistokoodiviite,
  lisätiedot: Option[MigriAmmatillisenOpiskeluoikeudenLisätiedot],
  suoritukset: List[MigriAmmatillisenTutkinnonSuoritus],
) extends MigriOpiskeluoikeus

case class MigriAmmatillisenOpiskeluoikeudenLisätiedot(
  majoitus: Option[List[Aikajakso]],
  @SensitiveData(Set(Rooli.MIGRI))
  sisäoppilaitosmainenMajoitus: Option[List[Aikajakso]],
  ulkomaanjaksot: Option[List[Aikajakso]],
  koulutusvienti: Option[Boolean],
)

case class MigriAmmatillisenOpiskeluoikeudenTila(
  opiskeluoikeusjaksot: List[MigriAmmatillinenOpiskeluoikeusjakso]
)

case class MigriAmmatillinenOpiskeluoikeusjakso(
  alku: LocalDate,
  tila: Koodistokoodiviite,
  @KoodistoUri("opintojenrahoitus")
  opintojenRahoitus: Option[Koodistokoodiviite]
)

case class MigriAmmatillisenTutkinnonSuoritus(
  koulutusmoduuli: MigriAmmatillisenTutkinnonSuorituksenKoulutusmoduuli,
  vahvistus: Option[MigriVahvistus],
  suoritustapa: Option[Koodistokoodiviite],
  suorituskieli: Option[Koodistokoodiviite],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("ammatillinentutkinto")
  @KoodistoKoodiarvo("ammatillinentutkintoosittainen")
  tyyppi: Koodistokoodiviite,
  tutkintonimike: Option[List[Koodistokoodiviite]],
  alkamispäivä: Option[LocalDate],
  @SkipSerialization
  osaamisenHankkimistavat: Option[List[MigriOsaamisenHankkimistapajakso]],
  osasuoritukset: Option[List[MigriAmmatillisenOsasuoritus]],
) extends MigriSuoritus {
  // Migri saa osaamisen hankkimistavat nimellä osaamisenHankkimistapa.
  @SyntheticProperty
  def osaamisenHankkimistapa: Option[List[MigriOsaamisenHankkimistapajakso]] = osaamisenHankkimistavat
}

case class MigriAmmatillisenTutkinnonSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriAmmatillisenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriAmmatillisenOsasuorituksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  kieli: Option[Koodistokoodiviite],
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriOsaamisenHankkimistapajakso(
  alku: LocalDate,
  loppu: Option[LocalDate],
  osaamisenHankkimistapa: MigriOsaamisenHankkimistapa
)

case class MigriOsaamisenHankkimistapa(
  tunniste: Koodistokoodiviite,
  oppisopimus: Option[MigriOppisopimus]
)

case class MigriOppisopimus(
  työnantaja: Yritys
)

case class MigriAmmatillisenOsasuoritus(
  koulutusmoduuli: MigriAmmatillisenOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("ammatillisentutkinnonosa")
  tyyppi: Koodistokoodiviite,
  tutkinnonOsanRyhmä: Option[Koodistokoodiviite],
  tutkinto: Option[MigriAmmatillisenTutkinnonSuorituksenKoulutusmoduuli],
  tunnustettu: Option[MigriOsaamisenTunnustaminen],
  lisätiedot: Option[List[AmmatillisenTutkinnonOsanLisätieto]],
  osasuoritukset: Option[List[MigriAmmatillisenOsasuorituksenOsasuoritus]],
) extends MigriOsasuoritus

case class MigriAmmatillisenOsasuorituksenOsasuoritus(
  koulutusmoduuli: MigriAmmatillisenOsasuorituksenOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("ammatillinenkorkeakouluopintoja")
  @KoodistoKoodiarvo("ammatillinenlukionopintoja")
  @KoodistoKoodiarvo("ammatillinenmuitaopintovalmiuksiatukeviaopintoja")
  @KoodistoKoodiarvo("ammatillisentutkinnonosaapienempikokonaisuus")
  @KoodistoKoodiarvo("ammatillisentutkinnonosanosaalue")
  tyyppi: Koodistokoodiviite,
  tunnustettu: Option[MigriOsaamisenTunnustaminen],
  lisätiedot: Option[List[AmmatillisenTutkinnonOsanLisätieto]],
) extends MigriOsasuorituksenOsasuoritus
