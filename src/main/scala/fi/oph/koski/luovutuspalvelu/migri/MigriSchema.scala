package fi.oph.koski.luovutuspalvelu.migri

import fi.oph.koski.koskiuser.Rooli
import java.time.{LocalDate, LocalDateTime}
import fi.oph.koski.schema._
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri, SensitiveData}
import fi.oph.scalaschema.annotation.{Description, Discriminator, SkipSerialization, SyntheticProperty}
import fi.oph.scalaschema.{ClassSchema, SchemaToJson}
import org.json4s.JValue


object MigriSchema {
  val palautettavatOpiskeluoikeustyypit: List[String] = List(
    OpiskeluoikeudenTyyppi.aikuistenperusopetus,
    OpiskeluoikeudenTyyppi.ammatillinenkoulutus,
    OpiskeluoikeudenTyyppi.diatutkinto,
    OpiskeluoikeudenTyyppi.ibtutkinto,
    OpiskeluoikeudenTyyppi.internationalschool,
    OpiskeluoikeudenTyyppi.korkeakoulutus,
    OpiskeluoikeudenTyyppi.lukiokoulutus,
    OpiskeluoikeudenTyyppi.perusopetus,
    OpiskeluoikeudenTyyppi.ylioppilastutkinto,
    // TODO: TOR-1685 Eurooppalainen koulu ja TOR-2052 EB-tutkinto: Pitää lisätä tietoluovutussopimuksiin ensin
  ).map(_.koodiarvo)

  lazy val schemaJson: JValue = SchemaToJson.toJsonSchema(KoskiSchema.createSchema(classOf[MigriOppija]).asInstanceOf[ClassSchema])
}

case class MigriOppija(
  henkilö: MigriHenkilo,
  opiskeluoikeudet: List[MigriOpiskeluoikeus],
  @Description("Yleisen kielitutkinnon opiskeluoikeudet. Palautetaan vain, kun kyselyparametri ykitiedot=true on annettu; tällöin opiskeluoikeudet-lista on tyhjä.")
  ykitiedot: Option[List[MigriYkiOpiskeluoikeus]] = None
)

case class MigriYkiOpiskeluoikeus(
  oid: Option[String],
  versionumero: Option[Int],
  oppilaitos: Option[Oppilaitos],
  koulutustoimija: Option[Koulutustoimija],
  tila: KielitutkinnonOpiskeluoikeudenTila,
  suoritukset: List[YleisenKielitutkinnonSuoritus],
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.kielitutkinto.koodiarvo)
  tyyppi: Koodistokoodiviite,
  aikaleima: Option[LocalDateTime],
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
)

case class MigriHenkilo(
  oid: String,
  hetu: Option[String],
  syntymäaika: Option[LocalDate],
  etunimet: String,
  sukunimi: String,
  kansalaisuus: Option[List[Koodistokoodiviite]]
)

sealed trait MigriOpiskeluoikeus {
  def oid: Option[String]
  def oppilaitos: Option[MigriOppilaitos]
  def alkamispäivä: Option[LocalDate]
  def päättymispäivä: Option[LocalDate]
  def tyyppi: Koodistokoodiviite
  def suoritukset: List[MigriSuoritus]
}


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

case class MigriIBOpiskeluoikeus(
  oid: Option[String],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[MigriOppilaitos],
  tila: MigriOpiskeluoikeudenTila,
  arvioituPäättymispäivä: Option[LocalDate],
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
  @Discriminator
  @KoodistoUri("opiskeluoikeudentyyppi")
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.ibtutkinto.koodiarvo)
  tyyppi: Koodistokoodiviite,
  lisätiedot: Option[MigriLukionOpiskeluoikeudenLisätiedot],
  suoritukset: List[MigriIBSuoritus],
) extends MigriOpiskeluoikeus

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

case class MigriOpiskeluoikeudenTila(
  opiskeluoikeusjaksot: List[MigriOpiskeluoikeusJakso]
)

case class MigriOpiskeluoikeusJakso(
  alku: LocalDate,
  tila: Koodistokoodiviite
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

case class MigriOppilaitos(
  nimi: Option[LocalizedString]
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

sealed trait MigriSuoritus {
  def koulutusmoduuli: MigriSuorituksenKoulutusmoduuli
  def vahvistus: Option[MigriVahvistus]
  def tyyppi: Koodistokoodiviite
  def osasuoritukset: Option[List[MigriOsasuoritus]]
}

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

case class MigriIBSuoritus(
  koulutusmoduuli: MigriIBSuorituksenKoulutusmoduuli,
  vahvistus: Option[MigriVahvistus],
  suorituskieli: Option[Koodistokoodiviite],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("ibtutkinto")
  @KoodistoKoodiarvo("preiboppimaara")
  tyyppi: Koodistokoodiviite,
  theoryOfKnowledge: Option[IBTheoryOfKnowledgeSuoritus],
  extendedEssay: Option[IBExtendedEssaySuoritus],
  creativityActionService: Option[IBCASSuoritus],
  osasuoritukset: Option[List[MigriIBOsasuoritus]],
) extends MigriSuoritus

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

case class MigriYlioppilastutkinnonSuoritus(
  koulutusmoduuli: MigriYlioppilastutkinnonSuorituksenKoulutusmoduuli,
  vahvistus: Option[MigriVahvistus],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("ylioppilastutkinto")
  tyyppi: Koodistokoodiviite,
  pakollisetKokeetSuoritettu: Option[Boolean],
  osasuoritukset: Option[List[MigriYlioppilastutkinnonOsasuoritus]],
) extends MigriSuoritus

sealed trait MigriSuorituksenKoulutusmoduuli {
  def tunniste: MigriKoodiviite
  def nimi: LocalizedString
}

case class MigriAikuistenPerusopetuksenSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriAikuistenPerusopetuksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  kieli: Option[Koodistokoodiviite],
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriAikuistenPerusopetuksenOsasuorituksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriAmmatillisenTutkinnonSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriAmmatillisenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriAmmatillisenOsasuorituksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  kieli: Option[Koodistokoodiviite],
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriDIASuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriDIAOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  kieli: Option[Koodistokoodiviite],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriDIAOsasuorituksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriIBSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriIBOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  oppimäärä: Option[Koodistokoodiviite],
  kieli: Option[Koodistokoodiviite],
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
  aine: Option[IBDPCoreAineRyhmäOppiaine],
) extends MigriOsasuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriIBOsasuorituksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriInternationalSchoolSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  diplomaType: Option[Koodistokoodiviite],
) extends MigriSuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriInternationalSchoolOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  kieli: Option[Koodistokoodiviite],
) extends MigriOsasuorituksenKoulutusmoduuli with NimiTunnisteesta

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

case class MigriLukionSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriLukionOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  oppimäärä: Option[Koodistokoodiviite],
  kieli: Option[Koodistokoodiviite],
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriLukionOsasuorituksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriPerusopetuksenSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriPerusopetuksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  kieli: Option[Koodistokoodiviite],
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriYlioppilastutkinnonSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with NimiTunnisteesta

case class MigriYlioppilastutkinnonOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriOsasuorituksenKoulutusmoduuli with NimiTunnisteesta

// Kosken koulutusmoduulin nimi lasketaan tunnisteesta eikä sitä tallenneta; Migri saa sen silti.
trait NimiTunnisteesta {
  def tunniste: MigriKoodiviite
  @SyntheticProperty
  def nimi: LocalizedString = tunniste.nimiTaiKoodiarvo
}

sealed trait MigriKoodiviite {
  def koodiarvo: String
  def nimiTaiKoodiarvo: LocalizedString
}

case class MigriKoodistokoodiviite(
  koodiarvo: String,
  nimi: Option[LocalizedString],
  lyhytNimi: Option[LocalizedString],
  @Discriminator
  koodistoUri: String,
  koodistoVersio: Option[Int]
) extends MigriKoodiviite {
  def nimiTaiKoodiarvo: LocalizedString = nimi.getOrElse(LocalizedString.unlocalized(koodiarvo))
}

case class MigriPaikallinenKoodi(
  koodiarvo: String,
  nimi: LocalizedString
) extends MigriKoodiviite {
  def nimiTaiKoodiarvo: LocalizedString = nimi
}

case class MigriVahvistus(
  päivä: LocalDate
)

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

sealed trait MigriOsasuorituksenKoulutusmoduuli {
  def tunniste: MigriKoodiviite
  def nimi: LocalizedString
}

sealed trait MigriOsasuoritus {
  def koulutusmoduuli: MigriOsasuorituksenKoulutusmoduuli
  def tyyppi: Koodistokoodiviite
}

sealed trait MigriOsasuorituksenOsasuoritus {
  def koulutusmoduuli: MigriOsasuorituksenKoulutusmoduuli
  def tyyppi: Koodistokoodiviite
}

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

case class MigriIBOsasuoritus(
  koulutusmoduuli: MigriIBOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("ibcore")
  @KoodistoKoodiarvo("iboppiaine")
  @KoodistoKoodiarvo("lukionmuuopinto")
  @KoodistoKoodiarvo("lukionoppiaine")
  @KoodistoKoodiarvo("preiboppiaine")
  tyyppi: Koodistokoodiviite,
  osasuoritukset: Option[List[MigriIBOsasuorituksenOsasuoritus]],
  suoritettuErityisenäTutkintona: Option[Boolean],
) extends MigriOsasuoritus

case class MigriIBOsasuorituksenOsasuoritus(
  koulutusmoduuli: MigriIBOsasuorituksenOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("ibcorekurssi")
  @KoodistoKoodiarvo("ibkurssi")
  @KoodistoKoodiarvo("lukionkurssi")
  @KoodistoKoodiarvo("lukionpaikallinenopintojakso")
  @KoodistoKoodiarvo("lukionvaltakunnallinenmoduuli")
  @KoodistoKoodiarvo("preibkurssi")
  tyyppi: Koodistokoodiviite,
  tunnustettu: Option[MigriOsaamisenTunnustaminen],
) extends MigriOsasuorituksenOsasuoritus

case class MigriInternationalSchoolOsasuoritus(
  koulutusmoduuli: MigriInternationalSchoolOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("internationalschoolcorerequirements")
  @KoodistoKoodiarvo("internationalschooldiplomaoppiaine")
  tyyppi: Koodistokoodiviite,
) extends MigriOsasuoritus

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

case class MigriPerusopetuksenOsasuoritus(
  koulutusmoduuli: MigriPerusopetuksenOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("perusopetuksenoppiaine")
  tyyppi: Koodistokoodiviite,
) extends MigriOsasuoritus

case class MigriYlioppilastutkinnonOsasuoritus(
  koulutusmoduuli: MigriYlioppilastutkinnonOsasuorituksenKoulutusmoduuli,
  arviointi: Option[List[MigriArviointi]],
  @KoodistoUri("suorituksentyyppi")
  @KoodistoKoodiarvo("ylioppilastutkinnonkoe")
  tyyppi: Koodistokoodiviite,
) extends MigriOsasuoritus

case class MigriArviointi(
  arvosana: MigriKoodiviite,
  hyväksytty: Boolean,
  @SkipSerialization
  päivä: Option[LocalDate]
) {
  // Migri saa päivän nimellä arviointiPäivä.
  @SyntheticProperty
  def arviointiPäivä: Option[LocalDate] = päivä
}

case class MigriOsaamisenTunnustaminen(
  selite: LocalizedString
)
