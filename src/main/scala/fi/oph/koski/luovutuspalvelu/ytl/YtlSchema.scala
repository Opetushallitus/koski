package fi.oph.koski.luovutuspalvelu.ytl

import java.time.{LocalDate, LocalDateTime}
import fi.oph.koski.henkilo.OppijaHenkilö
import fi.oph.koski.schema
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri}
import fi.oph.scalaschema.annotation.{Discriminator, IgnoreInAnyOfDeserialization, Title}
import fi.oph.scalaschema.{ClassSchema, SchemaToJson}
import org.json4s.JValue

object YtlSchema {
  lazy val schemaJson: JValue =
    SchemaToJson.toJsonSchema(schema.KoskiSchema.createSchema(classOf[YtlOppija]).asInstanceOf[ClassSchema])

  val schemassaTuetutOpiskeluoikeustyypit: List[String] =
    // TODO: TOR-1685 Eurooppalainen koulu ja TOR-2052 EB-tutkinto: Pitää lisätä tietoluovutussopimuksiin ensin
    List("lukiokoulutus", "ammatillinenkoulutus", "ibtutkinto", "internationalschool")
}

@Title("Oppija")
case class YtlOppija(
  henkilö: YtlHenkilö,
  opiskeluoikeudet: List[YtlOpiskeluoikeus]
)

@Title("Henkilö")
case class YtlHenkilö(
  oid: String,
  hetu: Option[String],
  syntymäaika: Option[LocalDate],
  etunimet: String,
  sukunimi: String,
  kutsumanimi: String,
  @KoodistoUri("kieli")
  äidinkieli: Option[schema.Koodistokoodiviite],
  turvakielto: Option[Boolean],
  pääoppijaOid: Option[String]
)

object YtlHenkilö {
  def apply(hlö: OppijaHenkilö, pääoppijaOid: Option[String], äidinkieli: Option[schema.Koodistokoodiviite]): YtlHenkilö = {
    YtlHenkilö(
      oid = hlö.oid,
      hetu = hlö.hetu,
      syntymäaika = hlö.syntymäaika,
      etunimet = hlö.etunimet,
      sukunimi = hlö.sukunimi,
      kutsumanimi = hlö.kutsumanimi,
      äidinkieli = äidinkieli,
      turvakielto = Some(hlö.turvakielto),
      pääoppijaOid = pääoppijaOid
    )
  }
}

trait YtlOpiskeluoikeus {
  @KoodistoUri("opiskeluoikeudentyyppi")
  @Discriminator
  def tyyppi: schema.Koodistokoodiviite
  def oid: Option[String]
  def aikaleima: Option[LocalDateTime]
  def oppilaitos: Option[YtlOppilaitos]
  def koulutustoimija: Option[YtlKoulutustoimija]
  def tila: YtlOpiskeluoikeudenTila
  def suoritukset: List[YtlGenericSuoritus]
  def lisätiedot: Option[YtlOpiskeluoikeudenLisätiedot]
  def organisaatiohistoria: Option[List[YtlOrganisaatioHistoria]]
  def alkamispäivä: Option[LocalDate]
  def päättymispäivä: Option[LocalDate]

  def siivoaTiedot(poistaOrganisaatiotiedot: Boolean = false): Option[YtlOpiskeluoikeus]

  def kaikkiMahdollisetOppilaitosOiditRakenteessa: Seq[String] =
    oppilaitosOidit ++ organisaatiohistorianOppilaitosOidit

  protected def oppilaitosOidit: Seq[String] =
    oppilaitos.map(_.oid).toSeq

  protected def organisaatiohistorianOppilaitosOidit: Seq[String] =
    this.organisaatiohistoria.map(_.map(_.oppilaitos.map(_.oid))).toSeq.flatten.flatten
}

trait YtlLaajatSuoritustiedotSisältäväOpiskeluoikeus extends YtlOpiskeluoikeus {
  def suoritukset: List[YtlSuoritusLaajatTiedot]

  override def kaikkiMahdollisetOppilaitosOiditRakenteessa: Seq[String] =
    super.kaikkiMahdollisetOppilaitosOiditRakenteessa ++ suoritustenToimipisteet ++ suoritustenVahvistustenOrganisaatiot

  private def suoritustenToimipisteet =
    this.suoritukset.flatMap(_.toimipiste.map(_.oid))

  private def suoritustenVahvistustenOrganisaatiot =
    this.suoritukset.flatMap(_.vahvistus.flatMap(_.myöntäjäOrganisaatio.flatMap {
    case o: YtlOrganisaatioWithOid => Some(o.oid)
    case _ => None
  }))
}

trait YtlGenericSuoritus {
  @KoodistoUri("suorituksentyyppi")
  @Discriminator
  def tyyppi: schema.Koodistokoodiviite
}

trait YtlSuoritusLaajatTiedot extends YtlGenericSuoritus {
  def koulutusmoduuli: YtlSuorituksenKoulutusmoduuli
  def toimipiste: Option[YtlOrganisaatioWithOid]
  def vahvistus: Option[YtlVahvistus]
  @KoodistoUri("kieli")
  def suorituskieli: schema.Koodistokoodiviite
}

trait YtlSuorituksenKoulutusmoduuli {
  @Discriminator
  def tunniste: schema.Koodistokoodiviite
}

@Title("Lukion opiskeluoikeus")
case class YtlLukionOpiskeluoikeus(
  oid: Option[String],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[YtlOppilaitos],
  koulutustoimija: Option[YtlKoulutustoimija],
  tila: YtlOpiskeluoikeudenTila,
  suoritukset: List[YtlLukionSuoritus],
  lisätiedot: Option[YtlOpiskeluoikeudenLisätiedot],
  @KoodistoKoodiarvo("lukiokoulutus")
  tyyppi: schema.Koodistokoodiviite,
  organisaatiohistoria: Option[List[YtlOrganisaatioHistoria]],
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
  oppimääräSuoritettu: Option[Boolean]
) extends YtlOpiskeluoikeus {
  def siivoaTiedot(poistaOrganisaatiotiedot: Boolean = false): Option[YtlOpiskeluoikeus] = {
    if (poistaOrganisaatiotiedot) {
      Some(this.copy(
        oppilaitos = None,
        koulutustoimija = None,
        organisaatiohistoria = None
      ))
    } else {
      Some(this)
    }
  }
}

@Title("Lukion suoritus")
case class YtlLukionSuoritus(
  @KoodistoKoodiarvo("lukionoppiaineenoppimaara")
  @KoodistoKoodiarvo("lukionaineopinnot")
  @KoodistoKoodiarvo("lukionoppimaara")
  tyyppi: schema.Koodistokoodiviite
) extends YtlGenericSuoritus

@Title("Ammatillinen opiskeluoikeus")
case class YtlAmmatillinenOpiskeluoikeus(
  oid: Option[String],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[YtlOppilaitos],
  koulutustoimija: Option[YtlKoulutustoimija],
  tila: YtlOpiskeluoikeudenTila,
  suoritukset: List[YtlAmmatillinenSuoritus],
  lisätiedot: Option[YtlOpiskeluoikeudenLisätiedot],
  @KoodistoKoodiarvo("ammatillinenkoulutus")
  tyyppi: schema.Koodistokoodiviite,
  organisaatiohistoria: Option[List[YtlOrganisaatioHistoria]],
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
) extends YtlLaajatSuoritustiedotSisältäväOpiskeluoikeus {
  def siivoaTiedot(poistaOrganisaatiotiedot: Boolean = false): Option[YtlOpiskeluoikeus] = {
    (suoritukset.isEmpty, poistaOrganisaatiotiedot) match {
      case (true, _) => None
      case (_, true) => Some(this.copy(
        oppilaitos = None,
        koulutustoimija = None,
        organisaatiohistoria = None,
        suoritukset = this.suoritukset.map(s => s.copy(
          toimipiste = None,
          vahvistus = s.vahvistus.map(v => v.copy(myöntäjäOrganisaatio = None)))
        )
      ))
      case _ => Some(this)
    }
  }
}

@Title("Ammatillinen suoritus")
case class YtlAmmatillinenSuoritus(
  @KoodistoKoodiarvo("ammatillinentutkinto")
  tyyppi: schema.Koodistokoodiviite,
  koulutusmoduuli: YtlAmmatillinenTutkintoKoulutus,
  toimipiste: Option[YtlOrganisaatioWithOid],
  vahvistus: Option[YtlVahvistus],
  suorituskieli: schema.Koodistokoodiviite
) extends YtlSuoritusLaajatTiedot

case class YtlAmmatillinenTutkintoKoulutus(
  @KoodistoUri("koulutus")
  tunniste: schema.Koodistokoodiviite,
  perusteenDiaarinumero: Option[String],
  perusteenNimi: Option[schema.LocalizedString],
  @KoodistoUri("koulutustyyppi")
  koulutustyyppi: Option[schema.Koodistokoodiviite]
) extends YtlSuorituksenKoulutusmoduuli

@Title("IB-tutkinnon opiskeluoikeus")
case class YtlIBOpiskeluoikeus(
  oid: Option[String],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[YtlOppilaitos],
  koulutustoimija: Option[YtlKoulutustoimija],
  tila: YtlOpiskeluoikeudenTila,
  suoritukset: List[YtlIBSuoritus],
  lisätiedot: Option[YtlOpiskeluoikeudenLisätiedot],
  @KoodistoKoodiarvo("ibtutkinto")
  tyyppi: schema.Koodistokoodiviite,
  organisaatiohistoria: Option[List[YtlOrganisaatioHistoria]],
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
) extends YtlLaajatSuoritustiedotSisältäväOpiskeluoikeus {
  def siivoaTiedot(poistaOrganisaatiotiedot: Boolean = false): Option[YtlOpiskeluoikeus] = {
    (suoritukset.isEmpty, poistaOrganisaatiotiedot) match {
      case (true, _) => None
      case (_, true) => Some(this.copy(
        oppilaitos = None,
        koulutustoimija = None,
        organisaatiohistoria = None,
        suoritukset = this.suoritukset.map(s => s.copy(
          toimipiste = None,
          vahvistus = s.vahvistus.map(v => v.copy(myöntäjäOrganisaatio = None)))
        )
      ))
      case _ => Some(this)
    }
  }
}

@Title("IB-suoritus")
case class YtlIBSuoritus(
  @KoodistoKoodiarvo("ibtutkinto")
  tyyppi: schema.Koodistokoodiviite,
  koulutusmoduuli: YtlIBTutkinto,
  toimipiste: Option[YtlOrganisaatioWithOid],
  vahvistus: Option[YtlVahvistus],
  suorituskieli: schema.Koodistokoodiviite
) extends YtlSuoritusLaajatTiedot

@Title("IB-tutkinto")
case class YtlIBTutkinto(
  @KoodistoUri("koulutus")
  @KoodistoKoodiarvo("301102")
  tunniste: schema.Koodistokoodiviite,
  koulutustyyppi: Option[schema.Koodistokoodiviite]
) extends YtlSuorituksenKoulutusmoduuli

@Title("International Schoolin opiskeluoikeus")
case class YtlInternationalSchoolOpiskeluoikeus(
  oid: Option[String],
  aikaleima: Option[LocalDateTime],
  oppilaitos: Option[YtlOppilaitos],
  koulutustoimija: Option[YtlKoulutustoimija],
  tila: YtlOpiskeluoikeudenTila,
  suoritukset: List[YtlInternationalSchoolSuoritus],
  lisätiedot: Option[YtlOpiskeluoikeudenLisätiedot],
  @KoodistoKoodiarvo("internationalschool")
  tyyppi: schema.Koodistokoodiviite,
  organisaatiohistoria: Option[List[YtlOrganisaatioHistoria]],
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
) extends YtlLaajatSuoritustiedotSisältäväOpiskeluoikeus {
  def siivoaTiedot(poistaOrganisaatiotiedot: Boolean = false): Option[YtlOpiskeluoikeus] = {
    (suoritukset.isEmpty, poistaOrganisaatiotiedot) match {
      case (true, _) => None
      case (_, true) => Some(this.copy(
        oppilaitos = None,
        koulutustoimija = None,
        organisaatiohistoria = None,
        suoritukset = this.suoritukset.map(s => s.copy(
          toimipiste = None,
          vahvistus = s.vahvistus.map(v => v.copy(myöntäjäOrganisaatio = None)))
        )
      ))
      case _ => Some(this)
    }
  }
}

@Title("International Schoolin suoritus")
case class YtlInternationalSchoolSuoritus(
  @KoodistoKoodiarvo("internationalschooldiplomavuosiluokka")
  tyyppi: schema.Koodistokoodiviite,
  koulutusmoduuli: YtlInternationalSchoolLuokkaAste,
  toimipiste: Option[YtlOrganisaatioWithOid],
  vahvistus: Option[YtlVahvistus],
  suorituskieli: schema.Koodistokoodiviite
) extends YtlSuoritusLaajatTiedot

@Title("International Schoolin luokka-aste")
case class YtlInternationalSchoolLuokkaAste(
  @KoodistoUri("internationalschoolluokkaaste")
  @KoodistoKoodiarvo("12")
  tunniste: schema.Koodistokoodiviite,
  @KoodistoUri("internationalschooldiplomatype")
  @KoodistoKoodiarvo("ib")
  @KoodistoKoodiarvo("ish")
  diplomaType: schema.Koodistokoodiviite
) extends YtlSuorituksenKoulutusmoduuli

trait YtlOrganisaatio

trait YtlOrganisaatioWithOid extends YtlOrganisaatio {
  @Discriminator
  def oid: String
  def nimi: Option[schema.LocalizedString]
  @KoodistoUri("kunta")
  def kotipaikka: Option[schema.Koodistokoodiviite]
}

@Title("Organisaatio-OID")
case class YtlOidOrganisaatio(
  oid: String,
  nimi: Option[schema.LocalizedString],
  kotipaikka: Option[schema.Koodistokoodiviite]
) extends YtlOrganisaatioWithOid

case class YtlKoulutustoimija(
  oid: String,
  nimi: Option[schema.LocalizedString],
  @Discriminator
  @Title("Y-tunnus")
  yTunnus: Option[String],
  kotipaikka: Option[schema.Koodistokoodiviite]
) extends YtlOrganisaatioWithOid

case class YtlOppilaitos(
  oid: String,
  @KoodistoUri("oppilaitosnumero")
  @Discriminator
  oppilaitosnumero: Option[schema.Koodistokoodiviite],
  nimi: Option[schema.LocalizedString],
  kotipaikka: Option[schema.Koodistokoodiviite]
) extends YtlOrganisaatioWithOid

@IgnoreInAnyOfDeserialization
case class YtlToimipiste(
  oid: String,
  nimi: Option[schema.LocalizedString],
  kotipaikka: Option[schema.Koodistokoodiviite]
) extends YtlOrganisaatioWithOid

case class YtlYritys(
  nimi: schema.LocalizedString,
  @Discriminator
  @Title("Y-tunnus")
  yTunnus: String
) extends YtlOrganisaatio

case class YtlTutkintotoimikunta(
  nimi: schema.LocalizedString,
  @Discriminator
  tutkintotoimikunnanNumero: String
) extends YtlOrganisaatio

case class YtlOpiskeluoikeudenTila(
  opiskeluoikeusjaksot: List[YtlOpiskeluoikeusjakso]
)

case class YtlOpiskeluoikeusjakso(
  alku: LocalDate,
  @KoodistoUri("koskiopiskeluoikeudentila")
  tila: schema.Koodistokoodiviite
)

case class YtlVahvistus(
  päivä: LocalDate,
  myöntäjäOrganisaatio: Option[YtlOrganisaatio]
)

case class YtlOpiskeluoikeudenLisätiedot(
  maksuttomuus: Option[List[schema.Maksuttomuus]],
  oikeuttaMaksuttomuuteenPidennetty: Option[List[schema.OikeuttaMaksuttomuuteenPidennetty]]
)

@Title("Organisaatiohistoria")
case class YtlOrganisaatioHistoria(
  muutospäivä: LocalDate,
  oppilaitos: Option[YtlOppilaitos],
  koulutustoimija: Option[YtlKoulutustoimija]
)
