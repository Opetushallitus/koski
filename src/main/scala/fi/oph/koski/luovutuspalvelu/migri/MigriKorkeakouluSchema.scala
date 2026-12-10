package fi.oph.koski.luovutuspalvelu.migri

import fi.oph.koski.koskiuser.Rooli
import java.time.LocalDate
import fi.oph.koski.schema._
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri, SensitiveData}
import fi.oph.scalaschema.annotation.Discriminator

case class MigriKorkeakoulunOpiskeluoikeus(
  oid: Option[String],
  oppilaitos: Option[MigriOppilaitos],
  tila: MigriOpiskeluoikeudenTila,
  arvioituPäättymispäivä: Option[LocalDate],
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
  @Discriminator
  @KoodistoUri("opiskeluoikeudentyyppi")
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.korkeakoulutus.koodiarvo)
  tyyppi: Koodistokoodiviite,
  lisätiedot: Option[MigriKorkeakoulunOpiskeluoikeudenLisätiedot],
  suoritukset: List[MigriKorkeakoulunSuoritus],
  @KoodistoUri("virtaopiskeluoikeudenluokittelu")
  luokittelu: Option[List[Koodistokoodiviite]] = None,
) extends MigriOpiskeluoikeus

case class MigriKorkeakoulunOpiskeluoikeudenLisätiedot(
  virtaOpiskeluoikeudenTyyppi: Option[Koodistokoodiviite],
  lukukausiIlmoittautuminen: Option[MigriLukukausi_Ilmoittautuminen],
  maksettavatLukuvuosimaksut: Option[List[KorkeakoulunOpiskeluoikeudenLukuvuosimaksu]],
  @SensitiveData(Set(Rooli.MIGRI))
  rahoituslähdeJaksot: Option[List[RahoituslähdeJakso]] = None,
)

case class MigriLukukausi_Ilmoittautuminen(
  ilmoittautumisjaksot: List[MigriLukukausi_Ilmoittautumisjakso]
)

case class MigriLukukausi_Ilmoittautumisjakso(
  alku: LocalDate,
  loppu: Option[LocalDate],
  tila: Koodistokoodiviite,
  maksetutLukuvuosimaksut: Option[MigriLukuvuosi_IlmoittautumisjaksonLukuvuosiMaksu]
)

case class MigriLukuvuosi_IlmoittautumisjaksonLukuvuosiMaksu(
  maksettu: Option[Boolean],
  summa: Option[Int],
  apuraha: Option[Int]
)

case class MigriKorkeakoulunSuoritus(
  koulutusmoduuli: MigriKorkeakoulunSuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  vahvistus: Option[MigriVahvistus],
  suorituskieli: Option[Koodistokoodiviite],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("korkeakoulunopintojakso")
  @KoodistoKoodiarvo("korkeakoulututkinto")
  @KoodistoKoodiarvo("muukorkeakoulunsuoritus")
  tyyppi: Koodistokoodiviite,
  osasuoritukset: Option[List[MigriKorkeakoulunOsasuoritus]],
  @KoodistoUri("virtaopsuorluokittelu")
  luokittelu: Option[List[Koodistokoodiviite]] = None,
) extends MigriSuoritus

case class MigriKorkeakoulunSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  nimi: LocalizedString,
  laajuus: Option[Laajuus],
) extends MigriSuorituksenKoulutusmoduuli

case class MigriKorkeakoulunOsasuorituksenKoulutusmoduuli(
  tunniste: MigriPaikallinenKoodi,
  nimi: LocalizedString,
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli

case class MigriKorkeakoulunOsasuorituksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriPaikallinenKoodi,
  nimi: LocalizedString,
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli

case class MigriPaikallinenKoodi(
  koodiarvo: String,
  nimi: LocalizedString
) extends MigriKoodiviite {
  def nimiTaiKoodiarvo: LocalizedString = nimi
}

case class MigriKorkeakoulunOsasuoritus(
  koulutusmoduuli: MigriKorkeakoulunOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("korkeakoulunopintojakso")
  tyyppi: Koodistokoodiviite,
  osasuoritukset: Option[List[MigriKorkeakoulunOsasuorituksenOsasuoritus]],
  @KoodistoUri("virtaopsuorluokittelu")
  luokittelu: Option[List[Koodistokoodiviite]],
) extends MigriOsasuoritus

case class MigriKorkeakoulunOsasuorituksenOsasuoritus(
  koulutusmoduuli: MigriKorkeakoulunOsasuorituksenOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("korkeakoulunopintojakso")
  tyyppi: Koodistokoodiviite,
) extends MigriOsasuorituksenOsasuoritus
