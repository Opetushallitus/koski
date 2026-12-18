package fi.oph.koski.luovutuspalvelu.migri

import java.time.{LocalDate, LocalDateTime}
import fi.oph.koski.schema._
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri}
import fi.oph.scalaschema.annotation.Discriminator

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

case class MigriIBSuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
) extends MigriSuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriIBOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  oppimäärä: Option[Koodistokoodiviite],
  kieli: Option[Koodistokoodiviite],
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
  aine: Option[IBDPCoreAineRyhmäOppiaine],
) extends MigriOsasuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

case class MigriIBOsasuorituksenOsasuorituksenKoulutusmoduuli(
  tunniste: MigriKoodiviite,
  pakollinen: Option[Boolean],
  laajuus: Option[Laajuus],
) extends MigriOsasuorituksenKoulutusmoduuli with MigriNimiTunnisteesta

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
