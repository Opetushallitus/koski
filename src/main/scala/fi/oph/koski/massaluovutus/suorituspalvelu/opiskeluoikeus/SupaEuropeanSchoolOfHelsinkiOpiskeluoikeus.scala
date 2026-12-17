package fi.oph.koski.massaluovutus.suorituspalvelu.opiskeluoikeus

import fi.oph.koski.schema._
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, KoodistoUri}
import fi.oph.koski.util.Optional.when
import fi.oph.scalaschema.annotation.{Description, Title}

import java.time.{LocalDate, LocalDateTime}

@Title("European School of Helsinki -opiskeluoikeus")
case class SupaEuropeanSchoolOfHelsinkiOpiskeluoikeus(
  oppijaOid: String,
  @KoodistoKoodiarvo(OpiskeluoikeudenTyyppi.europeanschoolofhelsinki.koodiarvo)
  tyyppi: Koodistokoodiviite,
  oid: String,
  koulutustoimija: Option[Koulutustoimija],
  oppilaitos: Option[Oppilaitos],
  tila: EuropeanSchoolOfHelsinkiOpiskeluoikeudenTila,
  alkamispäivä: Option[LocalDate],
  päättymispäivä: Option[LocalDate],
  suoritukset: List[SupaSecondaryUpperVuosiluokanSuoritus],
  versionumero: Option[Int],
  aikaleima: Option[LocalDateTime],
) extends SupaOpiskeluoikeus

object SupaEuropeanSchoolOfHelsinkiOpiskeluoikeus {
  def apply(oo: EuropeanSchoolOfHelsinkiOpiskeluoikeus, oppijaOid: String): SupaEuropeanSchoolOfHelsinkiOpiskeluoikeus =
    SupaEuropeanSchoolOfHelsinkiOpiskeluoikeus(
      oppijaOid = oppijaOid,
      tyyppi = oo.tyyppi,
      oid = oo.oid.get,
      koulutustoimija = oo.koulutustoimija,
      oppilaitos = oo.oppilaitos,
      tila = oo.tila,
      alkamispäivä = oo.alkamispäivä,
      päättymispäivä = oo.päättymispäivä,
      suoritukset = oo.suoritukset.flatMap {
        case s: SecondaryUpperVuosiluokanSuoritus => SupaSecondaryUpperVuosiluokanSuoritus(s)
        case _ => None
      },
      versionumero = oo.versionumero,
      aikaleima = oo.aikaleima
    )
}

@Title("S7-vuosiluokan suoritus")
case class SupaSecondaryUpperVuosiluokanSuoritus(
  @KoodistoKoodiarvo("europeanschoolofhelsinkivuosiluokkasecondaryupper")
  tyyppi: Koodistokoodiviite,
  koulutusmoduuli: SecondaryUpperLuokkaAste,
  alkamispäivä: Option[LocalDate],
  vahvistus: Option[SupaVahvistus],
  jääLuokalle: Boolean,
  osasuoritukset: Option[List[SupaSecondaryUpperOppiaineenSuoritusS7]],
) extends SupaSuoritus
  with SupaVahvistuksellinen

object SupaSecondaryUpperVuosiluokanSuoritus {
  def apply(s: SecondaryUpperVuosiluokanSuoritus): Option[SupaSecondaryUpperVuosiluokanSuoritus] =
    when(s.koulutusmoduuli.tunniste.koodiarvo == "S7") {
      SupaSecondaryUpperVuosiluokanSuoritus(
        tyyppi = s.tyyppi,
        koulutusmoduuli = s.koulutusmoduuli,
        alkamispäivä = s.alkamispäivä,
        vahvistus = s.vahvistus.map(v => SupaVahvistus(v.päivä)),
        jääLuokalle = s.jääLuokalle,
        osasuoritukset = s.osasuoritukset.map(_.collect {
          case os: SecondaryUpperOppiaineenSuoritusS7 => SupaSecondaryUpperOppiaineenSuoritusS7(os)
        }).filter(_.nonEmpty),
      )
    }
}

@Title("S7-oppiaineen suoritus")
case class SupaSecondaryUpperOppiaineenSuoritusS7(
  @KoodistoKoodiarvo("europeanschoolofhelsinkiosasuorituss7")
  tyyppi: Koodistokoodiviite,
  koulutusmoduuli: SecondaryOppiaine,
  suorituskieli: Koodistokoodiviite,
  @Description("Vain arviointikomponentit A, B ja Preliminary.")
  osasuoritukset: Option[List[SupaS7OppiaineenAlaosasuoritus]],
) extends SupaSuoritus
  with Suorituskielellinen

object SupaSecondaryUpperOppiaineenSuoritusS7 {
  private val palautettavatKomponentit = Set("A", "B", "Preliminary")

  def apply(s: SecondaryUpperOppiaineenSuoritusS7): SupaSecondaryUpperOppiaineenSuoritusS7 =
    SupaSecondaryUpperOppiaineenSuoritusS7(
      tyyppi = s.tyyppi,
      koulutusmoduuli = s.koulutusmoduuli,
      suorituskieli = s.suorituskieli,
      osasuoritukset = s.osasuoritukset
        .map(_.filter(os => palautettavatKomponentit.contains(os.koulutusmoduuli.tunniste.koodiarvo)).map(SupaS7OppiaineenAlaosasuoritus.apply))
        .filter(_.nonEmpty),
    )
}

@Title("S7-oppiaineen alaosasuoritus")
case class SupaS7OppiaineenAlaosasuoritus(
  @KoodistoKoodiarvo("europeanschoolofhelsinkialaosasuorituss7")
  tyyppi: Koodistokoodiviite,
  koulutusmoduuli: S7OppiaineKomponentti,
  arviointi: Option[List[SupaSecondaryS7PreliminaryMarkArviointi]],
) extends SupaSuoritus

object SupaS7OppiaineenAlaosasuoritus {
  def apply(s: S7OppiaineenAlaosasuoritus): SupaS7OppiaineenAlaosasuoritus =
    SupaS7OppiaineenAlaosasuoritus(
      tyyppi = s.tyyppi,
      koulutusmoduuli = s.koulutusmoduuli,
      arviointi = s.arviointi.map(_.map(SupaSecondaryS7PreliminaryMarkArviointi.apply)),
    )
}

case class SupaSecondaryS7PreliminaryMarkArviointi(
  @KoodistoUri("arviointiasteikkoeuropeanschoolofhelsinkis7preliminarymark")
  arvosana: Koodistokoodiviite,
  päivä: Option[LocalDate],
)

object SupaSecondaryS7PreliminaryMarkArviointi {
  def apply(a: SecondaryS7PreliminaryMarkArviointi): SupaSecondaryS7PreliminaryMarkArviointi =
    SupaSecondaryS7PreliminaryMarkArviointi(
      arvosana = a.arvosana,
      päivä = a.päivä,
    )
}
