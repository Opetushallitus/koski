package fi.oph.koski.luovutuspalvelu.kela

import fi.oph.koski.koskiuser.Rooli
import fi.oph.koski.schema
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, SensitiveData}
import fi.oph.scalaschema.annotation.{DefaultValue, Description, Title}

import java.time.{LocalDate, LocalDateTime}

@Title("Ammatillisen koulutuksen opiskeluoikeus")
@Description("Ammatillisen koulutuksen opiskeluoikeus")
case class KelaAmmatillinenOpiskeluoikeus(
  oid: Option[String],
  versionumero: Option[Int],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[KelaOppilaitos],
  koulutustoimija: Option[KelaKoulutustoimija],
  sisältyyOpiskeluoikeuteen: Option[KelaSisältäväOpiskeluoikeus],
  arvioituPäättymispäivä: Option[LocalDate],
  @DefaultValue(false)
  ostettu: Boolean = false,
  tila: KelaOpiskeluoikeudenTilaRahoitustiedoilla,
  suoritukset: List[KelaAmmatillinenPäätasonSuoritus],
  lisätiedot: Option[KelaAmmatillisenOpiskeluoikeudenLisätiedot],
  @KoodistoKoodiarvo("ammatillinenkoulutus")
  tyyppi: schema.Koodistokoodiviite,
  organisaatioHistoria: Option[List[KelaOrganisaatioHistoria]],
  organisaatiohistoria: Option[List[KelaOrganisaatioHistoria]]
) extends KelaOpiskeluoikeus {
  override def alkamispäivä: Option[LocalDate] = super.alkamispäivä
  override def päättymispäivä: Option[LocalDate] = super.päättymispäivä
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaAmmatillinenOpiskeluoikeus = copy(
    suoritukset = suoritukset.map(_.withHyväksyntämerkinnälläKorvattuArvosana)
  )
  override def withOrganisaatiohistoria: KelaOpiskeluoikeus = copy(
    organisaatioHistoria = organisaatiohistoria,
    organisaatiohistoria = None
  )
}

case class KelaAmmatillisenOpiskeluoikeudenLisätiedot(
  majoitus: Option[List[KelaAikajakso]],
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  sisäoppilaitosmainenMajoitus: Option[List[KelaAikajakso]],
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_SUPPEA, Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  vaativanErityisenTuenYhteydessäJärjestettäväMajoitus: Option[List[KelaAikajakso]],
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  erityinenTuki: Option[List[KelaAikajakso]],
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  vaativanErityisenTuenErityinenTehtävä: Option[List[KelaAikajakso]],
  ulkomaanjaksot: Option[List[KelaUlkomaanjakso]],
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  hojks: Option[KelaHojks],
  osaAikaisuusjaksot: Option[List[KelaOsaAikaisuusJakso]],
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  opiskeluvalmiuksiaTukevatOpinnot: Option[List[KelaOpiskeluvalmiuksiaTukevienOpintojenJakso]],
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  vankilaopetuksessa: Option[List[KelaAikajakso]],
  maksuttomuus: Option[List[KelaMaksuttomuus]],
  oikeuttaMaksuttomuuteenPidennetty: Option[List[KelaOikeuttaMaksuttomuuteenPidennetty]],
  koulutusvienti: Option[Boolean],
  siirtynytUusiinTutkinnonPerusteisiin: Option[Boolean],
) extends KelaOpiskeluoikeudenLisätiedot

@Title("Ammatillisen koulutuksen suoritus")
case class KelaAmmatillinenPäätasonSuoritus(
  koulutusmoduuli: KelaAmmatillisenSuorituksenKoulutusmoduuli,
  suoritustapa: Option[KelaKoodistokoodiviite],
  toimipiste: Option[KelaToimipiste],
  vahvistus: Option[KelaVahvistus],
  osasuoritukset: Option[List[KelaAmmatillinenOsasuoritus]],
  tyyppi: schema.Koodistokoodiviite,
  osaamisala: Option[List[KelaOsaamisalajakso]],
  toinenOsaamisala: Option[Boolean],
  alkamispäivä: Option[LocalDate],
  järjestämismuodot: Option[List[KelaJärjestämismuotojakso]],
  osaamisenHankkimistavat: Option[List[KelaOsaamisenHankkimistapajakso]],
  työssäoppimisjaksot: Option[List[KelaTyössäoppimisjakso]],
  koulutussopimukset: Option[List[KelaKoulutussopimusjakso]],
  tutkintonimike: Option[List[KelaKoodistokoodiviite]],
  toinenTutkintonimike: Option[Boolean],
  täydentääTutkintoa: Option[KelaTutkinto],     // Muu ammatillinen
  tutkinto: Option[KelaTutkinto],               // Näyttötutkintoon valmistava
  päättymispäivä: Option[LocalDate]         // Näyttötutkintoon valmistava
) extends KelaSuoritus {
  def withHyväksyntämerkinnälläKorvattuArvosana = copy(
    osasuoritukset = osasuoritukset.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana))
  )
}

@Title("Ammatillisen koulutuksen osasuoritus")
case class KelaAmmatillinenOsasuoritus(
  koulutusmoduuli: KelaAmmatillisenOsasuorituksenKoulutusmoduuli,
  liittyyTutkinnonOsaan: Option[KelaKoodistokoodiviite],
  liittyyTutkintoon: Option[KelaTutkinto],
  arviointi: Option[List[KelaAmmatillisenOsasuorituksenArviointi]],
  toimipiste: Option[KelaToimipiste],
  vahvistus: Option[KelaVahvistus],
  osasuoritukset: Option[List[KelaAmmatillinenOsasuoritus]],
  tyyppi: schema.Koodistokoodiviite,
  tutkinto: Option[KelaTutkinto],
  tutkinnonOsanRyhmä: Option[KelaKoodistokoodiviite],
  osaamisala: Option[List[KelaOsaamisalajakso]],
  alkamispäivä: Option[LocalDate],
  tunnustettu: Option[KelaOsaamisenTunnustaminen],
  toinenOsaamisala: Option[Boolean],
  toinenTutkintonimike: Option[Boolean],
  näyttö: Option[KelaNäyttö],
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KELA_LAAJA))
  lisätiedot: Option[List[KelaAmmatillisenTutkinnonOsanLisätieto]],
  korotettu: Option[KelaKoodistokoodiviite],
) extends KelaOsasuoritus {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaAmmatillinenOsasuoritus = copy(
    arviointi = arviointi.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
    osasuoritukset = osasuoritukset.map(_.map(_.withHyväksyntämerkinnälläKorvattuArvosana)),
    näyttö = näyttö.map(_.withHyväksyntämerkinnälläKorvattuArvosana)
  )
}

case class KelaAmmatillisenOsasuorituksenArviointi(
  arvosana: Option[schema.Koodistokoodiviite],
  hyväksytty: Option[Boolean],
  päivä: Option[LocalDate]
) extends KelaOsasuorituksenArviointi {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaAmmatillisenOsasuorituksenArviointi = copy(
    arvosana = None,
    hyväksytty = arvosana.map(schema.AmmatillinenKoodistostaLöytyväArviointi.hyväksytty)
  )
}

case class KelaAmmatillisenSuorituksenKoulutusmoduuli(
  tunniste: KelaKoodistokoodiviite,
  laajuus: Option[KelaLaajuus],
  perusteenDiaarinumero: Option[String],
  perusteenNimi: Option[schema.LocalizedString],
  koulutustyyppi: Option[KelaKoodistokoodiviite],
  pakollinen: Option[Boolean],
  kuvaus: Option[schema.LocalizedString],
  kieli: Option[KelaKoodistokoodiviite],
) extends KelaSuorituksenKoulutusmoduuli

case class KelaAmmatillisenOsasuorituksenKoulutusmoduuli(
  tunniste: KelaKoodistokoodiviite,
  laajuus: Option[KelaLaajuus],
  perusteenNimi: Option[schema.LocalizedString],
  pakollinen: Option[Boolean],
  kieli: Option[KelaKoodistokoodiviite],
) extends KelaOsasuorituksenKoulutusmoduuli

case class KelaHojks(
  opetusryhmä: KelaKoodistokoodiviite,
  alku: Option[LocalDate],
  loppu: Option[LocalDate]
)

case class KelaNäyttö(
  suorituspaikka: Option[KelaNäytönSuorituspaikka],
  suoritusaika: Option[KelaNäytönSuoritusaika],
  työssäoppimisenYhteydessä: Option[Boolean],
  arviointi: Option[KelaNäytönArviointi],
) {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaNäyttö = copy(arviointi = arviointi.map(_.withHyväksyntämerkinnälläKorvattuArvosana))
}

case class KelaNäytönSuorituspaikka(
  tunniste: KelaKoodistokoodiviite,
  kuvaus: schema.LocalizedString
)

case class KelaNäytönSuoritusaika(
  alku: LocalDate,
  loppu: LocalDate
)

case class KelaNäytönArviointi(
  arvosana: Option[schema.Koodistokoodiviite],
  hyväksytty: Option[Boolean],
  päivä: LocalDate,
) extends KelaSisältääHyväksyntämerkinnälläKorvatunArvosanan {
  def withHyväksyntämerkinnälläKorvattuArvosana: KelaNäytönArviointi = copy(
    arvosana = None,
    hyväksytty = arvosana.map(schema.AmmatillinenKoodistostaLöytyväArviointi.hyväksytty)
  )
}

case class KelaTutkinto(
  tunniste: KelaKoodistokoodiviite,
  perusteenDiaarinumero: Option[String],
  perusteenNimi: Option[schema.LocalizedString],
  koulutustyyppi: Option[KelaKoodistokoodiviite]
)

case class KelaAmmatillisenTutkinnonOsanLisätieto(
  @KoodistoKoodiarvo("mukautettu")
  tunniste: schema.Koodistokoodiviite,
  kuvaus: schema.LocalizedString
)

trait KelaOsaamisenHankkimistapa {
  def tunniste: KelaKoodistokoodiviite
}

case class KelaOsaamisenHankkimistapaIlmanLisätietoja (
  tunniste: KelaKoodistokoodiviite
) extends KelaOsaamisenHankkimistapa

case class KelaOppisopimuksellinenOsaamisenHankkimistapa (
  tunniste: KelaKoodistokoodiviite,
  oppisopimus: KelaOppisopimus
) extends KelaOsaamisenHankkimistapa

case class KelaOsaamisenHankkimistapajakso(
  alku: LocalDate,
  loppu: Option[LocalDate],
  osaamisenHankkimistapa: KelaOsaamisenHankkimistapa
)

case class KelaTyössäoppimisjakso(
  alku: LocalDate,
  loppu: Option[LocalDate],
  työssäoppimispaikka: Option[schema.LocalizedString],
  paikkakunta: KelaKoodistokoodiviite,
  maa: KelaKoodistokoodiviite,
  laajuus: KelaLaajuus
)

case class KelaKoulutussopimusjakso(
  alku: LocalDate,
  loppu: Option[LocalDate],
  työssäoppimispaikka: Option[schema.LocalizedString],
  paikkakunta: KelaKoodistokoodiviite,
  maa: KelaKoodistokoodiviite,
  @Title("Työssäoppimispaikan Y-tunnus")
  työssäoppimispaikanYTunnus: Option[String],
)

case class KelaJärjestämismuoto (
  tunniste: KelaKoodistokoodiviite
)

case class KelaJärjestämismuotojakso(
  alku: LocalDate,
  loppu: Option[LocalDate],
  järjestämismuoto: KelaJärjestämismuoto
)

case class KelaOppisopimus(
  työnantaja: KelaYritys,
  oppisopimuksenPurkaminen: Option[KelaOppisopimuksenPurkaminen]
)

case class KelaOppisopimuksenPurkaminen(
  päivä: LocalDate,
  purettuKoeajalla: Boolean
)

case class KelaYritys(
  nimi: schema.LocalizedString,
  yTunnus: String
)
