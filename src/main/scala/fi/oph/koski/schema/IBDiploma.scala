package fi.oph.koski.schema

import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri, MapOidOrganisaatioToOppilaitos}
import fi.oph.scalaschema.annotation._

import java.time.{LocalDate, LocalDateTime}

@Title("IB Diploman (IBO) opiskeluoikeus")
@Description("IBO:n (International Baccalaureate Organization) myöntämä IB Diploma. Tiedot tuodaan IBO:n IBIS-järjestelmän tulostiedostosta.")
case class IBDiplomaOpiskeluoikeus(
  oid: Option[String] = None,
  versionumero: Option[Int] = None,
  aikaleima: Option[LocalDateTime] = None,
  lähdejärjestelmänId: Option[LähdejärjestelmäId] = None,
  // IBO on koulutustoimija, joka on myös diploman oppilaitos.
  @MapOidOrganisaatioToOppilaitos
  oppilaitos: Option[Oppilaitos] = None,
  koulutustoimija: Option[Koulutustoimija] = None,
  arvioituPäättymispäivä: Option[LocalDate] = None,
  tila: IBDiplomaOpiskeluoikeudenTila,
  @MinItems(1)
  @MaxItems(1)
  suoritukset: List[IBDiplomanSuoritus],
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.ibdiplomaibo.koodiarvo)
  tyyppi: Koodistokoodiviite = OpiskeluoikeudenTyyppi.ibdiplomaibo,
  organisaatiohistoria: Option[List[OpiskeluoikeudenOrganisaatiohistoria]] = None,
  lähdejärjestelmäkytkentäPurettu: Option[LähdejärjestelmäkytkennänPurkaminen] = None,
  @Description("Opiskelijan tunniste IBO:n järjestelmässä")
  iboTunniste: String,
) extends KoskeenTallennettavaOpiskeluoikeus {
  override def withOppilaitos(oppilaitos: Oppilaitos) = this.copy(oppilaitos = Some(oppilaitos))
  override def withKoulutustoimija(koulutustoimija: Koulutustoimija) = this.copy(koulutustoimija = Some(koulutustoimija))
  override def lisätiedot: Option[OpiskeluoikeudenLisätiedot] = None
  override def sisältyyOpiskeluoikeuteen: Option[SisältäväOpiskeluoikeus] = None
}

case class IBDiplomaOpiskeluoikeudenTila(
  @MinItems(1)
  opiskeluoikeusjaksot: List[IBDiplomaOpiskeluoikeusjakso]
) extends OpiskeluoikeudenTila

case class IBDiplomaOpiskeluoikeusjakso(
  alku: LocalDate,
  @KoodistoKoodiarvo("valmistunut")
  @KoodistoKoodiarvo("mitatoity")
  tila: Koodistokoodiviite,
) extends KoskiOpiskeluoikeusjakso

@Title("IB Diploman (IBO) suoritus")
case class IBDiplomanSuoritus(
  @Title("Koulutus")
  koulutusmoduuli: IBTutkinto = IBTutkinto(),
  toimipiste: OrganisaatioWithOid,
  vahvistus: Option[Päivämäärävahvistus] = None,
  @Description("Tutkintokerta, jossa diploma myönnettiin")
  examinationSession: IBExaminationSession,
  @Description("Diploman kokonaispistemäärä")
  @MinValue(0)
  @MaxValue(45)
  totalPoints: Option[Int] = None,
  @Description("Oppiaineista Extended Essay ja Theory of Knowledge saadut pisteet")
  @MinValue(0)
  @MaxValue(3)
  corePoints: Option[Int] = None,
  @Description("Diploman tulos")
  @KoodistoUri("ibdiplomaresult")
  result: Koodistokoodiviite,
  @Description("Diplomaan sisältyy korotuksia tai uusintoja")
  retake: Boolean = false,
  @KoodistoKoodiarvo("ibdiplomaibo")
  tyyppi: Koodistokoodiviite = Koodistokoodiviite("ibdiplomaibo", "suorituksentyyppi"),
  override val osasuoritukset: Option[List[IBDiplomanOsasuoritus]] = None
) extends KoskeenTallennettavaPäätasonSuoritus with Toimipisteellinen with Arvioinniton

@Title("IB Diploma (IBO) examination session")
@Description("IB Diploma (IBO) examination session, joita on vuosittain kaksi: toukokuu ja marraskuu")
case class IBExaminationSession(
  year: Int,
  @MinValue(1)
  @MaxValue(12)
  month: Int,
)

trait IBDiplomanOsasuoritus extends Vahvistukseton with DuplikaatitSallittu {
  @Description("Tutkintokerta, jossa tulos on saatu")
  def examinationSession: IBExaminationSession
}

@Title("IB Diploman (IBO) oppiaineen suoritus")
case class IBDiplomanOppiaineenSuoritus(
  @Title("Oppiaine")
  koulutusmoduuli: IBDiplomanOppiaine,
  examinationSession: IBExaminationSession,
  arviointi: Option[List[IBDiplomanOppiaineenArviointi]] = None,
  @KoodistoKoodiarvo("ibdiplomanibooppiaine")
  tyyppi: Koodistokoodiviite = Koodistokoodiviite("ibdiplomanibooppiaine", "suorituksentyyppi")
) extends IBDiplomanOsasuoritus

@Title("IB Diploman (IBO) additional subject -suoritus")
@Description("Oppiaine, joka ei kuulu diploman vaatimuksiin eikä vaikuta kokonaispistemäärään")
case class IBDiplomanAdditionalSubjectSuoritus(
  @Title("Oppiaine")
  koulutusmoduuli: IBDiplomanOppiaine,
  examinationSession: IBExaminationSession,
  arviointi: Option[List[IBDiplomanOppiaineenArviointi]] = None,
  @KoodistoKoodiarvo("ibdiplomaniboadditionalsubject")
  tyyppi: Koodistokoodiviite = Koodistokoodiviite("ibdiplomaniboadditionalsubject", "suorituksentyyppi")
) extends IBDiplomanOsasuoritus

@Title("IB Diploman (IBO) core-suoritus")
case class IBDiplomanCoreSuoritus(
  @Title("Oppiaine")
  koulutusmoduuli: IBDiplomanCoreOppiaine,
  examinationSession: IBExaminationSession,
  arviointi: Option[List[IBDiplomanCoreArviointi]] = None,
  @KoodistoKoodiarvo("ibdiplomanibocore")
  tyyppi: Koodistokoodiviite = Koodistokoodiviite("ibdiplomanibocore", "suorituksentyyppi")
) extends IBDiplomanOsasuoritus

trait IBDiplomanOppiaine extends IBOppiaine with Laajuudeton {
  // Valinnainen, koska extended essayn aineella ei ole tasoa (vrt. IBTaso).
  @Description("Oppiaineen taso: Higher Level (HL) tai Standard Level (SL)")
  @KoodistoUri("oppiaineentasoib")
  def taso: Option[Koodistokoodiviite]
}

@Title("Muu IB Diploman (IBO) oppiaine")
case class IBDiplomanMuuOppiaine(
  tunniste: Koodistokoodiviite,
  taso: Option[Koodistokoodiviite]
) extends IBDiplomanOppiaine with MuuOppiaineIB

@Title("IB Diploman (IBO) kielioppiaine")
case class IBDiplomanKieliOppiaine(
  tunniste: Koodistokoodiviite,
  taso: Option[Koodistokoodiviite],
  @Discriminator
  kieli: Koodistokoodiviite
) extends IBDiplomanOppiaine with KieliOppiaineIB

trait IBDiplomanCoreOppiaine extends IBOppiaine with Laajuudeton

@Title("IB Diploman (IBO) Theory of Knowledge")
case class IBDiplomanTheoryOfKnowledge(
  @Description("Oppiaineen Theory of Knowledge tunniste")
  @KoodistoKoodiarvo("TOK")
  tunniste: Koodistokoodiviite = Koodistokoodiviite("TOK", "oppiaineetib")
) extends IBDiplomanCoreOppiaine

@Title("IB Diploman (IBO) Extended Essay")
case class IBDiplomanExtendedEssay(
  @Description("Oppiaineen Extended Essay tunniste")
  @KoodistoKoodiarvo("EE")
  tunniste: Koodistokoodiviite = Koodistokoodiviite("EE", "oppiaineetib"),
  @Description("Oppiaine, josta extended essay on kirjoitettu")
  aine: Option[IBDiplomanOppiaine] = None
) extends IBDiplomanCoreOppiaine

@Title("IB Diploman (IBO) oppiaineen arviointi")
case class IBDiplomanOppiaineenArviointi(
  @KoodistoUri("arviointiasteikkoib")
  arvosana: Koodistokoodiviite,
) extends IBArviointi {
  override def arviointipäivä: Option[LocalDate] = None
}

@Title("IB Diploman (IBO) core-arviointi")
case class IBDiplomanCoreArviointi(
  arvosana: Koodistokoodiviite,
) extends CoreRequirementsArvionti {
  override def arviointipäivä: Option[LocalDate] = None
}
