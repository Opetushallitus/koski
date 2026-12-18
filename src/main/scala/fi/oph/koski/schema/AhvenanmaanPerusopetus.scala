package fi.oph.koski.schema

import java.time.{LocalDate, LocalDateTime}

import fi.oph.koski.koskiuser.Rooli
import fi.oph.koski.schema.annotation._
import fi.oph.scalaschema.annotation._
import mojave.{Traversal, traversal}

// Ahvenanmaan perusopetuksen skeema (TOR-2587), haarautettu NuortenPerusopetus.scala:sta
// tietomalliluonnoksen mukaan: https://wiki.eduuni.fi/spaces/ophPPK/pages/721432495
// Luonnoksessa poistettaviksi merkityt kentät on pudotettu. Kentät, joita Ahvenanmaan työryhmä ei ole
// vielä vahvistanut, on merkitty TODO TOR-2587 -kommentein. Päätökset on kirjattu wikisivun alasivulle
// Päivitykset.
//
// - Manner-Suomen perusopetuksen validoinnit eivät koske tätä skeemaa, koska ne kohdistuvat
//   manner-Suomen luokkiin. Ahvenanmaan säännöt ovat AhvenanmaanPerusopetuksenValidationissa ja
//   KoskiValidatorin Ahvenanmaa-haaroissa.
// - Perusteen diaarinumero on ÅLR2020/9841, mutta opetussuunnitelma ei ole ePerusteissa, joten
//   ePerusteet-validointia ei tehdä (ks. TutkintoRakenneValidator).
//
// Avoin kysymys: HenkilövahvistusPaikkakunnalla sallii myöntäjäorganisaatioksi myös
// tutkintotoimikunnan ja yrityksen, joita wiki ei halua. Rajaus vaatisi Ahvenanmaalle oman
// vahvistusluokan.
//
// Tuotannossa tallennus estetään features.disabledPäätasonSuoritusLuokat-asetuksella
// (AhvenanmaanPerusopetuksenVuosiluokanSuoritus, AhvenanmaanPerusopetuksenOppimääränSuoritus,
// AhvenanmaanAikuistenPerusopetuksenOppimääränSuoritus), kunnes tyyppi otetaan käyttöön.

@Description("Ahvenanmaan perusopetuksen opiskeluoikeus")
case class AhvenanmaanPerusopetuksenOpiskeluoikeus(
  oid: Option[String] = None,
  versionumero: Option[Int] = None,
  aikaleima: Option[LocalDateTime] = None,
  lähdejärjestelmänId: Option[LähdejärjestelmäId] = None,
  oppilaitos: Option[Oppilaitos],
  koulutustoimija: Option[Koulutustoimija] = None,
  tila: AhvenanmaanPerusopetuksenOpiskeluoikeudenTila,
  lisätiedot: Option[AhvenanmaanPerusopetuksenOpiskeluoikeudenLisätiedot] = None,
  suoritukset: List[AhvenanmaanPerusopetuksenPäätasonSuoritus],
  @KoodistoKoodiarvo("ahvenanmaanperusopetus")
  tyyppi: Koodistokoodiviite =
    Koodistokoodiviite("ahvenanmaanperusopetus", koodistoUri = "opiskeluoikeudentyyppi"),
  organisaatiohistoria: Option[List[OpiskeluoikeudenOrganisaatiohistoria]] = None,
  lähdejärjestelmäkytkentäPurettu: Option[LähdejärjestelmäkytkennänPurkaminen] = None,
) extends KoskeenTallennettavaOpiskeluoikeus {
  @Description("Oppijan oppimäärän päättymispäivä")
  override def päättymispäivä: Option[LocalDate] = super.päättymispäivä
  override def withOppilaitos(oppilaitos: Oppilaitos) = this.copy(oppilaitos = Some(oppilaitos))
  override def withKoulutustoimija(koulutustoimija: Koulutustoimija) =
    this.copy(koulutustoimija = Some(koulutustoimija))
  override def arvioituPäättymispäivä = None
  override def sisältyyOpiskeluoikeuteen: Option[SisältäväOpiskeluoikeus] = None
}

object AhvenanmaanPerusopetuksenOpiskeluoikeus {
  val päätasonSuorituksetTraversal: Traversal[Oppija, Suoritus] = traversal[Oppija]
    .field[Seq[Opiskeluoikeus]]("opiskeluoikeudet").items
    .ifInstanceOf[AhvenanmaanPerusopetuksenOpiskeluoikeus]
    .field[List[Suoritus]]("suoritukset").items

  val osasuoritustenArvioinnitTraversal: Traversal[Suoritus, Option[List[Arviointi]]] = traversal[Suoritus]
    .ifInstanceOf[AhvenanmaanPerusopetuksenPäätasonSuoritus]
    .field[Option[List[Suoritus]]]("osasuoritukset").items.items
    .field[Option[List[Arviointi]]]("arviointi")

  val vastuuJaYhteistyöArvioTraversal: Traversal[Suoritus, Option[AhvenanmaanPerusopetuksenVastuuJaYhteistyöArviointi]] = traversal[Suoritus]
    .ifInstanceOf[AhvenanmaanPerusopetuksenVuosiluokanSuoritus]
    .field[Option[AhvenanmaanPerusopetuksenVastuuJaYhteistyöArviointi]]("vastuuJaYhteistyöArvio")

  val pakollistenOppiaineidenLaajuudetTraversal: Traversal[Suoritus, Option[LaajuusVuosiviikkotunneissa]] = traversal[Suoritus]
    .field[Option[List[Suoritus]]]("osasuoritukset").items.items
    .ifInstanceOf[AhvenanmaanPerusopetuksenOppiaineenSuoritus]
    .field[AhvenanmaanPerusopetuksenOppiaine]("koulutusmoduuli")
    .filter(_.pakollinen)
    .field[Option[LaajuusVuosiviikkotunneissa]]("laajuus")
}

// Manner-Suomen lisätiedoista on jäljellä vain kotiopetusjaksot. Alkuvaihe on vain muille kuin
// oppivelvollisille (ks. AhvenanmaanPerusopetuksenValidation).
case class AhvenanmaanPerusopetuksenOpiskeluoikeudenLisätiedot(
  @Description("Kotiopetusjaksot huoltajan päätöksestä alkamis- ja päättymispäivineen.")
  @Tooltip("Kotiopetusjaksot huoltajan päätöksestä alkamis- ja päättymispäivineen.")
  kotiopetusjaksot: Option[List[Aikajakso]] = None,
  @Description("Muiden kuin oppivelvollisten alkuvaiheen (Inledningsskedet) opintojen alkamis- ja päättymispäivä. Päättövaiheen alkamispäivä kirjataan oppimäärän suoritukselle.")
  alkuvaihe: Option[Aikajakso] = None,
) extends OpiskeluoikeudenLisätiedot

// Käytetään valtakunnallista koskiopiskeluoikeudentila-koodistoa, mutta
// peruutettu-tilaa ei sallita.
case class AhvenanmaanPerusopetuksenOpiskeluoikeudenTila(
  @MinItems(1)
  opiskeluoikeusjaksot: List[AhvenanmaanPerusopetuksenOpiskeluoikeusjakso]
) extends OpiskeluoikeudenTila

case class AhvenanmaanPerusopetuksenOpiskeluoikeusjakso(
  alku: LocalDate,
  @KoodistoKoodiarvo("eronnut")
  @KoodistoKoodiarvo("katsotaaneronneeksi")
  @KoodistoKoodiarvo("lasna")
  @KoodistoKoodiarvo("mitatoity")
  @KoodistoKoodiarvo("valiaikaisestikeskeytynyt")
  @KoodistoKoodiarvo("valmistunut")
  tila: Koodistokoodiviite
) extends KoskiOpiskeluoikeusjakso

// ---------- Päätason suoritukset ----------

trait AhvenanmaanPerusopetuksenPäätasonSuoritus
  extends KoskeenTallennettavaPäätasonSuoritus
  with Toimipisteellinen
  with Suorituskielellinen

@Description("Ahvenanmaan perusopetuksen vuosiluokan suoritus. Nämä suoritukset näkyvät lukuvuositodistuksella.")
case class AhvenanmaanPerusopetuksenVuosiluokanSuoritus(
  @Title("Luokka-aste")
  koulutusmoduuli: AhvenanmaanPerusopetuksenLuokkaAste,
  @Description("Luokan tunniste, esimerkiksi 9C.")
  luokka: String,
  toimipiste: OrganisaatioWithOid,
  override val alkamispäivä: Option[LocalDate] = None,
  @Description("Varsinaisen todistuksen saantipäivämäärä")
  vahvistus: Option[HenkilövahvistusPaikkakunnalla] = None,
  @KoodistoUri("perusopetuksensuoritustapa")
  suoritustapa: Option[Koodistokoodiviite] = None,
  suorituskieli: Koodistokoodiviite,
  @Description("Tieto siitä, että oppilas jää luokalle")
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KAIKKI_TIEDOT))
  @DefaultValue(false)
  @Title("Oppilas jää luokalle")
  jääLuokalle: Boolean = false,
  vastuuJaYhteistyöArvio: Option[AhvenanmaanPerusopetuksenVastuuJaYhteistyöArviointi] = None,
  @Title("Oppiaineet")
  override val osasuoritukset: Option[List[AhvenanmaanOppiaineenTaiToimintaAlueenSuoritus]] = None,
  todistuksellaNäkyvätLisätiedot: Option[LocalizedString] = None,
  @KoodistoKoodiarvo("ahvenanmaanperusopetuksenvuosiluokka")
  tyyppi: Koodistokoodiviite =
    Koodistokoodiviite("ahvenanmaanperusopetuksenvuosiluokka", koodistoUri = "suorituksentyyppi"),
) extends AhvenanmaanPerusopetuksenPäätasonSuoritus with Luokallinen with Arvioinniton

@Title("Ahvenanmaan perusopetuksen oppimäärän suoritus")
@Description("Ahvenanmaan perusopetuksen koko oppimäärän suoritus. Nämä suoritukset näkyvät päättötodistuksella.")
case class AhvenanmaanPerusopetuksenOppimääränSuoritus(
  koulutusmoduuli: AhvenanmaanPerusopetus,
  toimipiste: OrganisaatioWithOid,
  vahvistus: Option[HenkilövahvistusPaikkakunnalla] = None,
  @KoodistoUri("perusopetuksensuoritustapa")
  suoritustapa: Koodistokoodiviite,
  suorituskieli: Koodistokoodiviite,
  override val osasuoritukset: Option[List[AhvenanmaanOppiaineenTaiToimintaAlueenSuoritus]] = None,
  todistuksellaNäkyvätLisätiedot: Option[LocalizedString] = None,
  @KoodistoKoodiarvo("ahvenanmaanperusopetuksenoppimaara")
  tyyppi: Koodistokoodiviite =
    Koodistokoodiviite("ahvenanmaanperusopetuksenoppimaara", koodistoUri = "suorituksentyyppi"),
) extends AhvenanmaanPerusopetuksenPäätasonSuoritus with Arvioinniton

// Aikuisopiskelijat ("muut kuin oppivelvolliset") erotetaan oppivelvollisten oppimäärän
// suorituksesta tyyppi-kentän koodiarvolla. Ainoa rakenteellinen ero on alkamispäivä, koska
// opiskeluoikeudella ei ole vuosiluokkasuorituksia, joilta se muuten löytyisi (ks.
// KoskiValidator.validatePäätasonSuoritukset). Alkamispäivä on päättövaiheen alku; alkuvaiheen
// jakso on opiskeluoikeuden lisätiedoissa.
@Title("Ahvenanmaan perusopetuksen oppimäärän suoritus (muut kuin oppivelvolliset)")
@Description("Ahvenanmaan perusopetuksen oppimäärän suoritus muille kuin oppivelvollisille. Nämä suoritukset näkyvät päättötodistuksella.")
case class AhvenanmaanAikuistenPerusopetuksenOppimääränSuoritus(
  koulutusmoduuli: AhvenanmaanPerusopetus,
  toimipiste: OrganisaatioWithOid,
  @Description("Päättövaiheen alkamispäivä")
  override val alkamispäivä: Option[LocalDate] = None,
  vahvistus: Option[HenkilövahvistusPaikkakunnalla] = None,
  @KoodistoUri("perusopetuksensuoritustapa")
  suoritustapa: Koodistokoodiviite,
  suorituskieli: Koodistokoodiviite,
  override val osasuoritukset: Option[List[AhvenanmaanOppiaineenTaiToimintaAlueenSuoritus]] = None,
  todistuksellaNäkyvätLisätiedot: Option[LocalizedString] = None,
  @KoodistoKoodiarvo("ahvenanmaanperusopetuksenoppimaaraaikuiset")
  tyyppi: Koodistokoodiviite =
    Koodistokoodiviite("ahvenanmaanperusopetuksenoppimaaraaikuiset", koodistoUri = "suorituksentyyppi"),
) extends AhvenanmaanPerusopetuksenPäätasonSuoritus with Arvioinniton

// Aineopiskelijan suoritusta (vrt. NuortenPerusopetuksenOppiaineenOppimääränSuoritus) ei ole:
// wikin mukaan aineopiskeluoikeuksia ei ainakaan vielä tehdä.

// ---------- Osasuoritukset ----------

sealed trait AhvenanmaanOppiaineenTaiToimintaAlueenSuoritus
  extends Suoritus
  with MahdollisestiSuorituskielellinen

@Description("Ahvenanmaan perusopetuksen oppiaineen suoritus osana oppimäärän tai vuosiluokan suoritusta.")
case class AhvenanmaanPerusopetuksenOppiaineenSuoritus(
  koulutusmoduuli: AhvenanmaanPerusopetuksenOppiaine,
  @SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KAIKKI_TIEDOT, Rooli.SUORITUSJAKO_KATSELIJA))
  @DefaultValue(false)
  mukautettuOppimäärä: Boolean = false,
  arviointi: Option[List[AhvenanmaanPerusopetuksenOppiaineenArviointi]] = None,
  suorituskieli: Option[Koodistokoodiviite] = None,
  @KoodistoKoodiarvo("ahvenanmaanperusopetuksenoppiaine")
  tyyppi: Koodistokoodiviite =
    Koodistokoodiviite("ahvenanmaanperusopetuksenoppiaine", koodistoUri = "suorituksentyyppi"),
  @KoodistoUri("perusopetuksensuoritustapa")
  @KoodistoKoodiarvo("erityinentutkinto")
  suoritustapa: Option[Koodistokoodiviite] = None,
) extends AhvenanmaanOppiaineenTaiToimintaAlueenSuoritus with Vahvistukseton

@Description("Ahvenanmaan perusopetuksen toiminta-alueen suoritus osana oppimäärän tai vuosiluokan suoritusta.")
@SensitiveData(Set(Rooli.LUOTTAMUKSELLINEN_KAIKKI_TIEDOT))
case class AhvenanmaanPerusopetuksenToimintaAlueenSuoritus(
  @Title("Toiminta-alue")
  koulutusmoduuli: AhvenanmaanPerusopetuksenToimintaAlue,
  arviointi: Option[List[AhvenanmaanPerusopetuksenOppiaineenArviointi]] = None,
  suorituskieli: Option[Koodistokoodiviite] = None,
  @KoodistoKoodiarvo("ahvenanmaanperusopetuksentoimintaalue")
  tyyppi: Koodistokoodiviite =
    Koodistokoodiviite("ahvenanmaanperusopetuksentoimintaalue", koodistoUri = "suorituksentyyppi"),
) extends AhvenanmaanOppiaineenTaiToimintaAlueenSuoritus with Vahvistukseton

// ---------- Arvioinnit ----------

sealed trait AhvenanmaanPerusopetuksenOppiaineenArviointi
  extends Arviointi

@Description("Numeerinen arviointi asteikolla 4 (underkänd) - 10 (utmärkt)")
case class NumeerinenAhvenanmaanPerusopetuksenOppiaineenArviointi(
  @KoodistoUri("ahvenanmaanarviointiasteikkoyleissivistava")
  @KoodistoKoodiarvo("4")
  @KoodistoKoodiarvo("5")
  @KoodistoKoodiarvo("6")
  @KoodistoKoodiarvo("7")
  @KoodistoKoodiarvo("8")
  @KoodistoKoodiarvo("9")
  @KoodistoKoodiarvo("10")
  arvosana: Koodistokoodiviite,
  @Description("Päivämäärä, jolloin arviointi on annettu. Muoto YYYY-MM-DD.")
  päivä: Option[LocalDate]
) extends AhvenanmaanPerusopetuksenOppiaineenArviointi with KoodistostaLöytyväArviointi {
  def arviointipäivä = päivä
  def arvioitsijat = None
  def hyväksytty = arvosana.koodiarvo != "4"
}

@Description("Sanallinen arviointi; koodiarvot G (godkänd), D (deltagit), U (underkänd).")
case class SanallinenAhvenanmaanPerusopetuksenOppiaineenArviointi(
  @KoodistoUri("ahvenanmaanarviointiasteikkoyleissivistava")
  @KoodistoKoodiarvo("G")
  @KoodistoKoodiarvo("D")
  @KoodistoKoodiarvo("U")
  arvosana: Koodistokoodiviite = Koodistokoodiviite("G", "ahvenanmaanarviointiasteikkoyleissivistava"),
  @Description("Päivämäärä, jolloin arviointi on annettu. Muoto YYYY-MM-DD.")
  päivä: Option[LocalDate] = None
) extends AhvenanmaanPerusopetuksenOppiaineenArviointi with KoodistostaLöytyväArviointi {
  def arviointipäivä = päivä
  def arvioitsijat = None
  def hyväksytty = arvosana.koodiarvo != "U"
}

// "Ansvar och samarbete" – Ahvenanmaan vastine käyttäytymisen arvioinnille.
@Description("Vastuu ja yhteistyö (Ansvar och samarbete) -arviointi. Sallittu arvo G (godkänd).")
@IgnoreInAnyOfDeserialization
case class AhvenanmaanPerusopetuksenVastuuJaYhteistyöArviointi(
  @KoodistoUri("ahvenanmaanarviointiasteikkoyleissivistava")
  @KoodistoKoodiarvo("G")
  arvosana: Koodistokoodiviite = Koodistokoodiviite("G", "ahvenanmaanarviointiasteikkoyleissivistava"),
  @Hidden
  päivä: Option[LocalDate] = None
) extends KoodistostaLöytyväArviointi {
  def arviointipäivä = päivä
  def arvioitsijat = None
  def hyväksytty = true
}

// ---------- Koulutusmoduulit ----------

@Description("Ahvenanmaan perusopetuksen tunnistetiedot")
case class AhvenanmaanPerusopetus(
  perusteenDiaarinumero: Option[String],
  @KoodistoKoodiarvo("201101")
  tunniste: Koodistokoodiviite = Koodistokoodiviite("201101", koodistoUri = "koulutus"),
  koulutustyyppi: Option[Koodistokoodiviite] = None
) extends Perusopetus

@Title("Ahvenanmaan perusopetuksen luokka-aste")
@Description("Ahvenanmaan perusopetuksen luokka-asteen (1-9) tunnistetiedot")
case class AhvenanmaanPerusopetuksenLuokkaAste(
  @KoodistoUri("perusopetuksenluokkaaste")
  @Title("Luokka-aste")
  tunniste: Koodistokoodiviite,
  perusteenDiaarinumero: Option[String],
  // TODO TOR-2587: koulutustyyppi on Ahvenanmaan työryhmältä vielä vahvistamatta.
  koulutustyyppi: Option[Koodistokoodiviite] = None,
) extends KoodistostaLöytyväKoulutusmoduuli with Laajuudeton with PerusopetuksenDiaarinumerollinenKoulutus {
  override def laajuus = None
  def luokkaAste = tunniste.koodiarvo
}

@Description("Ahvenanmaan perusopetuksen toiminta-alueen tunnistetiedot")
case class AhvenanmaanPerusopetuksenToimintaAlue(
  @KoodistoUri("ahvenanmaanperusopetuksentoimintaalue")
  tunniste: Koodistokoodiviite,
  laajuus: Option[LaajuusVuosiviikkotunneissa] = None
) extends KoodistostaLöytyväKoulutusmoduuli with KoulutusmoduuliValinnainenLaajuus

// ---------- Oppiaineet ----------

trait AhvenanmaanPerusopetuksenOppiaine
  extends PerusopetuksenOppiaine
  with KoulutusmoduuliValinnainenLaajuus {
  @Tooltip("Oppiaineen laajuus vuosiviikkotunteina.")
  def laajuus: Option[LaajuusVuosiviikkotunneissa]
}

@Title("Oppiaine")
case class AhvenanmaanPerusopetuksenMuuOppiaine(
  @KoodistoUri("ahvenanmaankoskioppiaineetyleissivistava")
  @KoodistoKoodiarvo("SV")
  @KoodistoKoodiarvo("SVA")
  @KoodistoKoodiarvo("MA")
  @KoodistoKoodiarvo("OM")
  @KoodistoKoodiarvo("BI")
  @KoodistoKoodiarvo("GE")
  @KoodistoKoodiarvo("FYKE")
  @KoodistoKoodiarvo("FY")
  @KoodistoKoodiarvo("KE")
  @KoodistoKoodiarvo("TE")
  @KoodistoKoodiarvo("RELI")
  @KoodistoKoodiarvo("HI")
  @KoodistoKoodiarvo("MU")
  @KoodistoKoodiarvo("SA")
  @KoodistoKoodiarvo("KU")
  @KoodistoKoodiarvo("KS")
  @KoodistoKoodiarvo("TX")
  @KoodistoKoodiarvo("TN")
  @KoodistoKoodiarvo("ID")
  @KoodistoKoodiarvo("HEKO")
  @KoodistoKoodiarvo("EH")
  tunniste: Koodistokoodiviite,
  pakollinen: Boolean = true,
  perusteenDiaarinumero: Option[String] = None,
  override val laajuus: Option[LaajuusVuosiviikkotunneissa] = None,
  kuvaus: Option[LocalizedString] = None
) extends AhvenanmaanPerusopetuksenOppiaine
  with KoodistostaLöytyväKoulutusmoduuli

// Ahvenanmaalla on vain "vieras kieli" (ei toista kotimaista).
case class AhvenanmaanPerusopetuksenVierasKieli(
  @KoodistoUri("ahvenanmaankoskioppiaineetyleissivistava")
  @KoodistoKoodiarvo("A1")
  @KoodistoKoodiarvo("A2")
  @KoodistoKoodiarvo("B1")
  @KoodistoKoodiarvo("B2")
  tunniste: Koodistokoodiviite,
  @Description("Mikä kieli on kyseessä")
  @KoodistoUri("kielivalikoima")
  kieli: Koodistokoodiviite,
  pakollinen: Boolean = true,
  perusteenDiaarinumero: Option[String] = None,
  override val laajuus: Option[LaajuusVuosiviikkotunneissa] = None,
  kuvaus: Option[LocalizedString] = None
) extends AhvenanmaanPerusopetuksenOppiaine
  with Kieliaine
  with KoodistostaLöytyväKoulutusmoduuli

case class AhvenanmaanPerusopetuksenPaikallinenOppiaine(
  tunniste: PaikallinenKoodi,
  laajuus: Option[LaajuusVuosiviikkotunneissa] = None,
  kuvaus: LocalizedString,
  perusteenDiaarinumero: Option[String] = None,
  @DefaultValue(false)
  pakollinen: Boolean = false
) extends AhvenanmaanPerusopetuksenOppiaine with PerusopetuksenPaikallinenOppiaine
