package fi.oph.koski.schema

import fi.oph.koski.ehoks.EhoksOppija
import fi.oph.koski.hakemuspalvelu.HakemuspalveluOppija
import fi.oph.koski.kios.KiosOppija
import fi.oph.koski.luovutuspalvelu.hsl.HslResponse
import fi.oph.koski.luovutuspalvelu.kela.KelaOppija
import fi.oph.koski.luovutuspalvelu.migri.MigriOppija
import fi.oph.koski.luovutuspalvelu.sdg.SdgOppija
import fi.oph.koski.luovutuspalvelu.valvira.ValviraOppija
import fi.oph.koski.luovutuspalvelu.ytl.YtlOppija
import fi.oph.koski.omadataoauth2.{OmaDataOAuth2AktiivisetJaPäättyneetOpiskeluoikeudet, OmaDataOAuth2KaikkiOpiskeluoikeudet, OmaDataOAuth2KaikkiOpiskeluoikeudetJaValintatiedot, OmaDataOAuth2SuoritetutTutkinnot}
import fi.oph.koski.schema.annotation.{KoodistoKoodiarvo, SensitiveData}
import fi.oph.scalaschema._
import fi.oph.scalaschema.annotation.DefaultValue
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

import java.time.LocalDate
import scala.collection.mutable

// Kumppanin skeeman pitää olla Kosken skeeman osajoukko: kumppani voi jättää kenttiä pois ja rajata arvoja, mutta ei
// nimetä kenttiä uudelleen, muuttaa niiden tyyppiä tai keksiä uusia. Kenttä, joka Koskessa voi puuttua, ei saa olla
// kumppanilla pakollinen: kumppanin skeemaan suoraan luettava opiskeluoikeus kaatuisi siihen. Mukana ovat myös muut
// integraatiot, jotka lukevat Kosken tietoja omaan skeemaansa (eHOKS, Hakemuspalvelu, KIOS). Suomi.fi:n vastaus on
// oppilaitoksittain koottu näkymä eikä Kosken tietojen osajoukko, joten se ei ole mukana.
class ExternalSchemaSpec extends AnyFreeSpec with Matchers {

  private val kumppanit: List[(String, Class[_])] = List(
    "Kela" -> classOf[KelaOppija],
    "SDG" -> classOf[SdgOppija],
    "YTL" -> classOf[YtlOppija],
    "Migri" -> classOf[MigriOppija],
    "Valvira" -> classOf[ValviraOppija],
    "HSL" -> classOf[HslResponse],
    "eHOKS" -> classOf[EhoksOppija],
    "Hakemuspalvelu" -> classOf[HakemuspalveluOppija],
    "KIOS" -> classOf[KiosOppija],
    "OmaData OAuth2 SUORITETUT_TUTKINNOT" -> classOf[OmaDataOAuth2SuoritetutTutkinnot],
    "OmaData OAuth2 AKTIIVISET_JA_PAATTYNEET_OPINNOT" -> classOf[OmaDataOAuth2AktiivisetJaPäättyneetOpiskeluoikeudet],
    "OmaData OAuth2 KAIKKI_TIEDOT" -> classOf[OmaDataOAuth2KaikkiOpiskeluoikeudet],
    "OmaData OAuth2 KAIKKI_TIEDOT_JA_VALINTATIEDOT" -> classOf[OmaDataOAuth2KaikkiOpiskeluoikeudetJaValintatiedot],
  )

  // Kentät, jotka eivät ole Kosken opiskeluoikeustietoja vaan tarkoituksella lisättyjä, eivätkä siksi poikkeamia.
  private val sallitutLisäykset: Map[String, String] = Map(
    "valintatiedot" -> "valintatiedot haetaan Ovarasta",
    "ykitiedot" -> "Migrin YKI-tiedot omana listanaan",
    "suostumuksenPaattymispaiva" -> "HSL:n suostumuksen tieto",
    "pääoppijaOid" -> "YTL:n henkilön oppijanumerorekisterin tieto",
    "tokenInfo" -> "OAuth2-tokenin tiedot",
    "oppilaitostyyppi" -> "organisaatiopalvelusta laskettu",
    "eurooppalainenTutkintojenViitekehysEQF" -> "täydennetään koodistosuhteista",
    "kansallinenTutkintojenViitekehysNQF" -> "täydennetään koodistosuhteista",
    "tunnustettuBoolean" -> "SDG:n laskema tunnustettu-kentästä",
  )

  // Poikkeamat, joita ei ole vielä korjattu. Lista saa vain lyhentyä: spec kaatuu sekä uuteen poikkeamaan että
  // korjattuun, jota ei ole poistettu listalta. "rajaamaton" tarkoittaa luokkaa, joka kattaa useamman Kosken luokan
  // ilman tyyppi-koodiarvon rajausta.
  private val tunnetutPoikkeamat: Map[String, Set[String]] = Map(
    "Kela" -> Set(
      "Henkilo.kutsumanimi: pakollinen, Koskessa valinnainen",
      "KelaAikuistenPerusopetuksenOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaAikuistenPerusopetuksenOsasuorituksenKoulutusmoduuli.kieli: ei Koskessa",
      "KelaAikuistenPerusopetuksenOsasuorituksenKoulutusmoduuli.pakollinen: ei Koskessa",
      "KelaAikuistenPerusopetuksenOsasuoritus.osasuoritukset: ei Koskessa",
      "KelaAikuistenPerusopetuksenOsasuoritus.tyyppi: rajaamaton",
      "KelaAikuistenPerusopetuksenSuoritus.tyyppi: rajaamaton",
      "KelaAmmatillinenOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaAmmatillinenOsasuoritus.korotettu: ei Koskessa",
      "KelaAmmatillinenOsasuoritus.liittyyTutkinnonOsaan: ei Koskessa",
      "KelaAmmatillinenOsasuoritus.liittyyTutkintoon: ei Koskessa",
      "KelaAmmatillinenOsasuoritus.lisätiedot: ei Koskessa",
      "KelaAmmatillinenOsasuoritus.osaamisala: ei Koskessa",
      "KelaAmmatillinenOsasuoritus.toimipiste: ei Koskessa",
      "KelaAmmatillinenOsasuoritus.toinenOsaamisala: ei Koskessa",
      "KelaAmmatillinenOsasuoritus.toinenTutkintonimike: ei Koskessa",
      "KelaAmmatillinenOsasuoritus.tunnustettu: ei Koskessa",
      "KelaAmmatillinenOsasuoritus.tutkinnonOsanRyhmä: ei Koskessa",
      "KelaAmmatillinenOsasuoritus.tutkinto: ei Koskessa",
      "KelaAmmatillinenOsasuoritus.tyyppi: rajaamaton",
      "KelaAmmatillinenOsasuoritus.vahvistus: ei Koskessa",
      "KelaAmmatillinenPäätasonSuoritus.tyyppi: rajaamaton",
      "KelaAmmatillisenOsasuorituksenKoulutusmoduuli.kieli: ei Koskessa",
      "KelaAmmatillisenOsasuorituksenKoulutusmoduuli.pakollinen: ei Koskessa",
      "KelaAmmatillisenOsasuorituksenKoulutusmoduuli.perusteenNimi: ei Koskessa",
      "KelaAmmatillisenSuorituksenKoulutusmoduuli.kieli: ei Koskessa",
      "KelaAmmatillisenSuorituksenKoulutusmoduuli.pakollinen: ei Koskessa",
      "KelaDIAOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaDIAOsasuorituksenKoulutusmoduuli.kieli: ei Koskessa",
      "KelaDIAOsasuorituksenKoulutusmoduuli.kurssinTyyppi: ei Koskessa",
      "KelaDIAOsasuorituksenKoulutusmoduuli.oppimäärä: ei Koskessa",
      "KelaDIAOsasuorituksenKoulutusmoduuli.osaAlue: ei Koskessa",
      "KelaDIAOsasuoritus.arviointi: ei Koskessa",
      "KelaDIAOsasuoritus.osasuoritukset: ei Koskessa",
      "KelaDIAOsasuoritus.tyyppi: rajaamaton",
      "KelaDIAOsasuoritus.vastaavuusTodistuksenTiedot: ei Koskessa",
      "KelaDIAOsasuoritus.vastaavuustodistuksenTiedot: ei Koskessa",
      "KelaDIAPäätasonSuoritus.tyyppi: rajaamaton",
      "KelaEBOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaESHOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaESHSecondaryUpperOppiaineenSuoritusS7.arviointi: ei Koskessa",
      "KelaEsiopetuksenOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaIBAineRyhmäOppiaine.pakollinen: ei Koskessa",
      "KelaIBKurssinSuoritus.suoritettuLukiodiplomina: ei Koskessa",
      "KelaIBKurssinSuoritus.suoritettuSuullisenaKielikokeena: ei Koskessa",
      "KelaIBKurssinSuoritus.tunnustettu: ei Koskessa",
      "KelaIBKurssinSuoritus.tyyppi: rajaamaton",
      "KelaIBOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaIBOppiaineenSuoritus.osasuoritukset: ei Koskessa",
      "KelaIBOppiaineenSuoritus.predictedArviointi: ei Koskessa",
      "KelaIBOsasuorituksenKoulutusmoduuli.aine: ei Koskessa",
      "KelaIBOsasuorituksenKoulutusmoduuli.kieli: ei Koskessa",
      "KelaIBOsasuorituksenKoulutusmoduuli.kurssinTyyppi: ei Koskessa",
      "KelaIBOsasuorituksenKoulutusmoduuli.oppimäärä: ei Koskessa",
      "KelaIBOsasuorituksenKoulutusmoduuli.pakollinen: ei Koskessa",
      "KelaIBOsasuorituksenKoulutusmoduuli.ryhmä: ei Koskessa",
      "KelaIBOsasuorituksenKoulutusmoduuli.taso: ei Koskessa",
      "KelaIBPäätasonSuoritus.tyyppi: rajaamaton",
      "KelaIBSuorituksenKoulutusmoduuli.koulutustyyppi: ei Koskessa",
      "KelaIBSuorituksenKoulutusmoduuli.laajuus: ei Koskessa",
      "KelaIBSuorituksenKoulutusmoduuli.pakollinen: ei Koskessa",
      "KelaInternationalSchoolOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaInternationalSchoolOsasuoritus.tyyppi: rajaamaton",
      "KelaInternationalSchoolPäätasonSuoritus.tyyppi: rajaamaton",
      "KelaKoodistokoodiviite.koodistoVersio: ei Koskessa",
      "KelaKoodistokoodiviite.lyhytNimi: ei Koskessa",
      "KelaKorkeakoulunOpiskeluoikeus.lähdejärjestelmänId: StringSchema, Koskessa LähdejärjestelmäId",
      "KelaLukionOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaLukionOsasuorituksenKoulutusmoduuli.oppimäärä: ei Koskessa",
      "KelaLukionOsasuoritus.osasuoritukset: ei Koskessa",
      "KelaLukionOsasuoritus.tyyppi: rajaamaton",
      "KelaLukionPäätasonSuoritus.tyyppi: rajaamaton",
      "KelaLuvaOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaLuvaOsasuorituksenKoulutusmoduuli.kurssinTyyppi: ei Koskessa",
      "KelaLuvaOsasuorituksenKoulutusmoduuli.oppimäärä: ei Koskessa",
      "KelaLuvaOsasuoritus.osasuoritukset: ei Koskessa",
      "KelaLuvaOsasuoritus.suoritettuLukiodiplomina: ei Koskessa",
      "KelaLuvaOsasuoritus.suoritettuSuullisenaKielikokeena: ei Koskessa",
      "KelaLuvaOsasuoritus.tunnustettu: ei Koskessa",
      "KelaLuvaOsasuoritus.tyyppi: rajaamaton",
      "KelaMUKSArviointi.päivä: ei Koskessa",
      "KelaMUKSOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaPerusopetukseenValmistavanOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaPerusopetukseenValmistavanOsasuoritus.tyyppi: rajaamaton",
      "KelaPerusopetuksenLisäopetuksenOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaPerusopetuksenLisäopetuksenOsasuoritus.tyyppi: rajaamaton",
      "KelaPerusopetuksenOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaPerusopetuksenOsasuoritus.tyyppi: rajaamaton",
      "KelaPerusopetuksenSuoritus.tyyppi: rajaamaton",
      "KelaTehostetunTuenPäätös.tukimuodot: ei Koskessa",
      "KelaTutkintokoulutukseenValmentavanOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaTutkintokoulutukseenValmentavanOpiskeluoikeus.sisältyyOpiskeluoikeuteen: ei Koskessa",
      "KelaTuvaOsasuoritus.osasuoritukset: ei Koskessa",
      "KelaTuvaOsasuoritus.tyyppi: rajaamaton",
      "KelaTuvaPäätasonSuoritus.tyyppi: rajaamaton",
      "KelaVapaanSivistystyönLukutaitokoulutuksenOsasuoritus.osasuoritukset: ei Koskessa",
      "KelaVapaanSivistystyönLukutaitokoulutuksenOsasuoritus.toimipiste: ei Koskessa",
      "KelaVapaanSivistystyönMaahanmuuttajienKototutumisenOsasuoritus.osasuoritukset: ei Koskessa",
      "KelaVapaanSivistystyönMaahanmuuttajienKototutumisenOsasuoritus.tyyppi: rajaamaton",
      "KelaVapaanSivistystyönOpiskeluoikeus.organisaatioHistoria: ei Koskessa",
      "KelaVapaanSivistystyönOsasuoritus.arviointi: ei Koskessa",
      "KelaVapaanSivistystyönOsasuoritus.osasuoritukset: ei Koskessa",
      "KelaVapaanSivistystyönOsasuoritus.tunnustettu: ei Koskessa",
      "KelaVapaanSivistystyönOsasuoritus.tyyppi: rajaamaton",
      "KelaVapaanSivistystyönSuorituksenKoulutusmoduuli.laajuus: ei Koskessa",
      "KelaYlioppilastutkinnonOsasuorituksenArvionti.päivä: ei Koskessa",
      "KelaYlioppilastutkinnonPäätasonSuoritus.alkamispäivä: ei Koskessa",
    ),
    "SDG" -> Set(
      "PaikallinenLukionKurssi2015.kurssinTyyppi: ei Koskessa",
      "SdgAmmatillinenKorkeakouluopintoja.tyyppi: rajaamaton",
      "SdgAmmatillinenKorkeakouluopintojenSuoritus.tyyppi: rajaamaton",
      "SdgAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus.tyyppi: rajaamaton",
      "SdgHenkilo.kutsumanimi: pakollinen, Koskessa valinnainen",
      "SdgLukionModuulinSuoritusMuissaOpinnoissa2019.tyyppi: rajaamaton",
      "SdgLukionOmanÄidinkielenOpinnot.laajuus: pakollinen, Koskessa valinnainen",
      "SdgMuunTutkinnonOsanSuoritus.tyyppi: rajaamaton",
      "SdgPreIBLukionModuulinSuoritusOppiaineissa2019.tyyppi: rajaamaton",
      "SdgYhteisenTutkinnonOsanOsaAlueenSuoritus.tyyppi: rajaamaton",
      "ValtakunnallinenLukionKurssi2015.kurssinTyyppi: ei Koskessa",
    ),
    "YTL" -> Set(
      "Tutkintotoimikunta.nimi: pakollinen, Koskessa valinnainen",
      "Yritys.nimi: pakollinen, Koskessa valinnainen",
      "Yritys.yTunnus: pakollinen, Koskessa valinnainen",
      "YtlHenkilö.kutsumanimi: pakollinen, Koskessa valinnainen",
    ),
    "Migri" -> Set(
      "MigriAikuistenPerusopetuksenOsasuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriAikuistenPerusopetuksenOsasuorituksenOsasuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriAikuistenPerusopetuksenSuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriAmmatillisenOsasuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriAmmatillisenOsasuorituksenOsasuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriAmmatillisenTutkinnonSuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriAmmatillisenTutkinnonSuoritus.osaamisenHankkimistapa: laskettu kenttä",
      "MigriArviointi.arviointiPäivä: laskettu kenttä",
      "MigriArviointi.päivä: ei Koskessa",
      "MigriDIAOsasuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriDIAOsasuorituksenOsasuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriDIASuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriIBOsasuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriIBOsasuorituksenOsasuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriIBSuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriInternationalSchoolOsasuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriInternationalSchoolSuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriKoodistokoodiviite.koodistoUri: pakollinen, Koskessa valinnainen",
      "MigriLukionOsasuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriLukionOsasuorituksenOsasuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriLukionSuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriPaikallinenKoodi.nimi: pakollinen, Koskessa valinnainen",
      "MigriPerusopetuksenOsasuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriPerusopetuksenSuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriYlioppilastutkinnonOsasuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
      "MigriYlioppilastutkinnonSuorituksenKoulutusmoduuli.nimi: laskettu kenttä",
    ),
    "Valvira" -> Set(
      "Henkilo.hetu: pakollinen, Koskessa valinnainen",
      "Koulutusmoduuli.koulutustyyppi: pakollinen, Koskessa valinnainen",
      "Koulutusmoduuli.perusteenDiaarinumero: pakollinen, Koskessa valinnainen",
      "ValviraOpiskeluoikeus.oppilaitos: pakollinen, Koskessa valinnainen",
    ),
    "HSL" -> Set(
      "HslAikuistenPerusopetuksenOpiskeluoikeus.tyyppi: rajaamaton",
      "HslAmmatillinenOpiskeluoikeus.tyyppi: rajaamaton",
      "HslAmmatillinenPäätasonSuoritus.tyyppi: rajaamaton",
      "HslDefaultPäätasonSuoritus.tyyppi: rajaamaton",
      "HslDiaOpiskeluoikeus.tyyppi: rajaamaton",
      "HslEBOpiskeluoikeus.tyyppi: rajaamaton",
      "HslEuropeanSchoolOfHelsinkiOpiskeluoikeus.tyyppi: rajaamaton",
      "HslIBOpiskeluoikeus.tyyppi: rajaamaton",
      "HslInternationalSchoolOpiskeluoikeus.tyyppi: rajaamaton",
      "HslKorkeakoulunOpiskeluoikeus.tyyppi: rajaamaton",
      "HslLukionOpiskeluoikeus.tyyppi: rajaamaton",
      "HslPerusopetukseenValmistavanOpetuksenOpiskeluoikeus.tyyppi: rajaamaton",
      "HslPerusopetuksenOpiskeluoikeus.tyyppi: rajaamaton",
      "HslTutkintokoulutukseenValmentavanOpiskeluoikeus.tyyppi: rajaamaton",
      "HslYlioppilastutkinnonOpiskeluoikeus.tyyppi: rajaamaton",
    ),
    "eHOKS" -> Set(
      "EhoksAmmatillinenOpiskeluoikeus.tyyppi: rajaamaton",
      "EhoksAmmatillisenTutkinnonSuoritus.tyyppi: rajaamaton",
      "EhoksMuunAmmatillisenKoulutuksenSuoritus.tyyppi: rajaamaton",
      "EhoksTuvaOpiskeluoikeus.tyyppi: rajaamaton",
      "EhoksTuvaSuoritus.tyyppi: rajaamaton",
    ),
    "Hakemuspalvelu" -> Set(
      "HakemuspalveluHenkilo.kutsumanimi: pakollinen, Koskessa valinnainen",
      "HakemuspalveluOpiskeluoikeusjakso.opintojenRahoitus: ei Koskessa",
    ),
    "KIOS" -> Set(
      "Henkilo.kutsumanimi: pakollinen, Koskessa valinnainen",
      "KiosOpiskeluoikeusjakso.opintojenRahoitus: ei Koskessa",
    ),
    "OmaData OAuth2 SUORITETUT_TUTKINNOT" -> Set(
      "SuoritetutTutkinnotMuunAmmatillisenKoulutuksenSuoritus.suoritustapa: ei Koskessa",
    ),
    "OmaData OAuth2 AKTIIVISET_JA_PAATTYNEET_OPINNOT" -> Set(
      "AktiivisetJaPäättyneetOpinnotEBTutkinnonOpiskeluoikeus.sisältyyOpiskeluoikeuteen: ei Koskessa",
      "AktiivisetJaPäättyneetOpinnotEuropeanSchoolOfHelsinkiOpiskeluoikeus.sisältyyOpiskeluoikeuteen: ei Koskessa",
      "AktiivisetJaPäättyneetOpinnotInternationalSchoolKoulutusmoduuli.koulutustyyppi: ei Koskessa",
      "AktiivisetJaPäättyneetOpinnotInternationalSchoolOpiskeluoikeus.sisältyyOpiskeluoikeuteen: ei Koskessa",
      "AktiivisetJaPäättyneetOpinnotMuunKuinSäännellynKoulutuksenOpiskeluoikeus.sisältyyOpiskeluoikeuteen: ei Koskessa",
      "AktiivisetJaPäättyneetOpinnotOpiskeluoikeusjakso.opintojenRahoitus: ei Koskessa",
      "AktiivisetJaPäättyneetOpinnotPaikallinenKoodi.nimi: pakollinen, Koskessa valinnainen",
      "AktiivisetJaPäättyneetOpinnotPaikallinenMuuAmmatillinenKoulutus.kuvaus: pakollinen, Koskessa valinnainen",
      "AktiivisetJaPäättyneetOpinnotPäätasonKoulutusmoduuli.perusteenDiaarinumero: ei Koskessa",
      "AktiivisetJaPäättyneetOpinnotPäätasonSuoritus.tyyppi: rajaamaton",
      "AktiivisetJaPäättyneetOpinnotTutkintokoulutukseenValmentavanOpiskeluoikeus.sisältyyOpiskeluoikeuteen: ei Koskessa",
    ),
  )

  kumppanit.foreach { case (nimi, luokka) =>
    s"$nimi on Kosken skeeman osajoukko" in {
      val poikkeamat = new Vertailu(luokka).poikkeamat.toSet.filterNot(sallittuLisäys)
      withClue(s"Uudet poikkeamat:\n${(poikkeamat -- tunnetutPoikkeamat.getOrElse(nimi, Set.empty)).toList.sorted.mkString("\n")}\n" +
        s"Korjatut, poista listalta:\n${(tunnetutPoikkeamat.getOrElse(nimi, Set.empty) -- poikkeamat).toList.sorted.mkString("\n")}\n") {
        poikkeamat should equal(tunnetutPoikkeamat.getOrElse(nimi, Set.empty))
      }
    }
  }

  // Kosken luottamuksellinen tieto (@SensitiveData) on luottamuksellista myös kumppanin skeemassa: vastaus sarjallistetaan
  // kutsujan sessiolla, joten annotaatio vaatii kumppanin käyttäjältä roolin käyttöoikeuspalvelussa. Ilman sitä tieto
  // muuttuisi kumppanin skeemassa huomaamatta tavalliseksi. Kumppani voi käyttää omia roolejaan (esim. Kelan
  // LUOTTAMUKSELLINEN_KELA_LAAJA). Luokkatason luottamuksellisuutta sarjallistus ei suodata, joten Kosken luottamuksellisen
  // luokan vastaava kumppanin luokka on aina puute. Lista saa vain lyhentyä.
  private val luottamuksellisuusPuuttuu: Map[String, Set[String]] = Map(
    "Kela" -> Set(
      "KelaAikuistenPerusopetuksenOpiskeluoikeudenLisätiedot.sisäoppilaitosmainenMajoitus: luottamuksellinen Koskessa",
      "KelaAmmatillisenOpiskeluoikeudenLisätiedot.opiskeluvalmiuksiaTukevatOpinnot: luottamuksellinen Koskessa",
      "KelaAmmatillisenOpiskeluoikeudenLisätiedot.sisäoppilaitosmainenMajoitus: luottamuksellinen Koskessa",
      "KelaAmmatillisenOpiskeluoikeudenLisätiedot.vankilaopetuksessa: luottamuksellinen Koskessa",
      "KelaLukionOpiskeluoikeudenLisätiedot.sisäoppilaitosmainenMajoitus: luottamuksellinen Koskessa",
      "KelaLuvaOpiskeluoikeudenLisätiedot.sisäoppilaitosmainenMajoitus: luottamuksellinen Koskessa",
      "KelaPerusopetuksenLisäopetuksenOpiskeluoikeudenLisätiedot.sisäoppilaitosmainenMajoitus: luottamuksellinen Koskessa",
      "KelaPerusopetuksenLisäopetuksenOsasuoritus: vastaa Kosken luottamuksellista luokkaa PerusopetuksenLisäopetuksenToiminta_AlueenSuoritus",
      "KelaPerusopetuksenOpiskeluoikeudenLisätiedot.sisäoppilaitosmainenMajoitus: luottamuksellinen Koskessa",
      "KelaPerusopetuksenOsasuoritus: vastaa Kosken luottamuksellista luokkaa PerusopetuksenToiminta_AlueenSuoritus",
      "KelaPerusopetuksenSuoritus.jääLuokalle: luottamuksellinen Koskessa",
      "KelaTehostetunTuenPäätös.tukimuodot: luottamuksellinen Koskessa",
      "KelaTuvaOpiskeluoikeudenLisätiedot.koulukoti: luottamuksellinen Koskessa",
      "KelaTuvaOpiskeluoikeudenLisätiedot.sisäoppilaitosmainenMajoitus: luottamuksellinen Koskessa",
      "KelaTuvaOpiskeluoikeudenLisätiedot.vankilaopetuksessa: luottamuksellinen Koskessa",
    ),
    "Migri" -> Set(
      "MigriAikuistenPerusopetuksenOpiskeluoikeudenLisätiedot.sisäoppilaitosmainenMajoitus: luottamuksellinen Koskessa",
      "MigriAmmatillisenOpiskeluoikeudenLisätiedot.sisäoppilaitosmainenMajoitus: luottamuksellinen Koskessa",
      "MigriKorkeakoulunOpiskeluoikeudenLisätiedot.rahoituslähdeJaksot: luottamuksellinen Koskessa",
      "MigriLukionOpiskeluoikeudenLisätiedot.sisäoppilaitosmainenMajoitus: luottamuksellinen Koskessa",
      "MigriPerusopetuksenOpiskeluoikeudenLisätiedot.sisäoppilaitosmainenMajoitus: luottamuksellinen Koskessa",
    ),
  )

  kumppanit.foreach { case (nimi, luokka) =>
    s"$nimi merkitsee Kosken luottamukselliset tiedot luottamuksellisiksi" in {
      val havaitut = new Vertailu(luokka).luottamuksellisuusPuuttuu
      val tunnetut = luottamuksellisuusPuuttuu.getOrElse(nimi, Set.empty)
      withClue(s"Uudet puutteet:\n${(havaitut -- tunnetut).toList.sorted.mkString("\n")}\n" +
        s"Korjatut, poista listalta:\n${(tunnetut -- havaitut).toList.sorted.mkString("\n")}\n") {
        havaitut should equal(tunnetut)
      }
    }
  }

  "Vertailu löytää" - {
    "uudelleen nimetyn ja väärän tyyppisen kentän, rajaamattoman tyypin ja pakollisen kentän, joka Koskessa voi puuttua" in {
      new Vertailu(classOf[VirheellinenKumppaninOppija]).poikkeamat.toSet should equal(Set(
        "VirheellinenKumppaninOpiskeluoikeus.tyyppi: rajaamaton",
        "VirheellinenKumppaninOpiskeluoikeus.oid: NumberSchema, Koskessa StringSchema",
        "VirheellinenKumppaninOpiskeluoikeus.alkamisPäivä: ei Koskessa",
        "VirheellinenKumppaninOpiskeluoikeus.arvioituPäättymispäivä: pakollinen, Koskessa valinnainen",
      ))
    }
    "eikä mitään Kosken osajoukosta" in {
      new Vertailu(classOf[KelvollinenKumppaninOppija]).poikkeamat shouldBe empty
    }
  }

  private def sallittuLisäys(poikkeama: String): Boolean = {
    val kenttä = poikkeama.takeWhile(_ != ':').dropWhile(_ != '.').drop(1)
    sallitutLisäykset.contains(kenttä) && (poikkeama.endsWith(": ei Koskessa") || poikkeama.endsWith(": laskettu kenttä"))
  }

  private class Vertailu(kumppaninLuokka: Class[_]) {
    private val kumppanin = määritykset(KoskiSchema.createSchema(kumppaninLuokka))
    private val kosken = määritykset(KoskiSchema.createSchema(classOf[Oppija]))
    private val muisti = mutable.Map[(DefinitionKey, DefinitionKey), List[String]]()

    private val puutteet = mutable.Set[String]()

    lazy val poikkeamat: List[String] =
      vertaa(KoskiSchema.createSchema(kumppaninLuokka), KoskiSchema.createSchema(classOf[Oppija]))

    lazy val luottamuksellisuusPuuttuu: Set[String] = {
      poikkeamat
      puutteet.toSet
    }

    private def luottamuksellinen(metadata: List[Metadata]): Boolean = metadata.exists(_.isInstanceOf[SensitiveData])

    private def tarkistaLuokka(a: ClassSchema, koski: ClassSchema): Unit =
      if (luottamuksellinen(koski.metadata)) puutteet += s"${lyhyt(a)}: vastaa Kosken luottamuksellista luokkaa ${lyhyt(koski)}"

    private def tarkistaKenttä(a: ClassSchema, p: Property, kosken: List[Property]): Unit =
      if (kosken.exists(q => luottamuksellinen(q.metadata)) && !luottamuksellinen(p.metadata))
        puutteet += s"${lyhyt(a)}.${p.key}: luottamuksellinen Koskessa"

    private def määritykset(schema: Schema): Map[DefinitionKey, SchemaWithClassName] = schema match {
      case s: SchemaWithDefinitions => (s :: s.definitions).map(d => d.definitionKey -> d).toMap
      case _ => Map.empty
    }

    // Tyyppiparametrista jää skeemaan viittaus scala.Nothingiin, jota ei voi luoda: se ei rajaa mitään.
    private def luoSkeema(luokka: String): Schema =
      if (luokka == "scala.Nothing") AnySchema() else KoskiSchema.createSchema(Class.forName(luokka))

    private def ratkaise(schema: Schema, määritykset: Map[DefinitionKey, SchemaWithClassName]): Schema = schema match {
      case OptionalSchema(s) => ratkaise(s, määritykset)
      case r: ClassRefSchema => määritykset.getOrElse(r.definitionKey,
        määritykset.values.find(_.fullClassName == r.fullClassName).getOrElse(luoSkeema(r.fullClassName)))
      case s => s
    }

    private def vertaa(k: Schema, koski: Schema): List[String] =
      (ratkaise(k, kumppanin), ratkaise(koski, kosken)) match {
        case (_, _: AnySchema | _: AnyObjectSchema) => Nil
        case (ListSchema(a), ListSchema(b)) => vertaa(a, b)
        case (a: AnyOfSchema, b) => a.alternatives.flatMap(vertaa(_, b)).distinct
        case (a: SchemaWithClassName, b: SchemaWithClassName) if a.fullClassName == b.fullClassName => Nil
        case (a: ClassSchema, b: AnyOfSchema) if b.alternatives.exists(_.fullClassName == a.fullClassName) => Nil
        case (a: ClassSchema, b: AnyOfSchema) => parasVastine(a, b.alternatives.map(ratkaise(_, kosken)))
        case (a: ClassSchema, b: ClassSchema) => vertaaLuokkia(a, b)
        case (a: SimpleSchema, b: SimpleSchema) if a.getClass == b.getClass => Nil
        case (a, b) => List(s": ${kuvaus(a)}, Koskessa ${kuvaus(b)}")
      }

    // Kumppanin luokka voi koota yhteen useamman Kosken luokan (esim. kaikki ammatillisen osasuorituksen luokat), joten
    // kenttää verrataan union-tyypin vaihtoehtoihin, ensisijaisesti saman tyyppi-koodiarvon luokkiin: kentän pitää
    // löytyä samannimisenä ja yhteensopivana jostain niistä.
    private def parasVastine(a: ClassSchema, vaihtoehdot: List[Schema]): List[String] = {
      val luokat = vaihtoehdot.collect { case c: ClassSchema => c }
      val samaTyyppi = luokat.filter(b => tyypit(b).intersect(tyypit(a)).nonEmpty)
      val ehdokkaat = if (samaTyyppi.nonEmpty) samaTyyppi else luokat
      // Kosken luokat sanovat tyyppi-koodiarvollaan, mitä ne ovat; kumppanin luokan pitää sanoa sama, eikä kattaa
      // rajaamattomana kaikkia.
      val yleistetty =
        if (luokat.exists(tyypit(_).nonEmpty) && a.properties.exists(_.key == "tyyppi") && tyypit(a).isEmpty)
          List(s"${lyhyt(a)}.tyyppi: rajaamaton")
        else Nil
      ehdokkaat.foreach(tarkistaLuokka(a, _))
      if (ehdokkaat.isEmpty) List(s"${lyhyt(a)}: ei vastinetta Kosken unionissa")
      else yleistetty ++ a.properties.flatMap { p =>
        val vastineet = ehdokkaat.flatMap(b => b.properties.find(_.key == p.key).map(b -> _))
        tarkistaKenttä(a, p, vastineet.map(_._2))
        if (vastineet.isEmpty) List(puuttuu(a, p))
        else pakollisuus(a, p, vastineet.map(_._2)) ++
          vertaaUseaan(p.schema, vastineet.map(_._2.schema)).map(v => if (v.startsWith(":")) s"${lyhyt(a)}.${p.key}$v" else v)
      }.distinct
    }

    // Kenttä, joka löytyy usealta Kosken luokalta, saa vastata mitä tahansa niistä.
    private def vertaaUseaan(k: Schema, kosken: List[Schema]): List[String] = {
      val ratkaistut = kosken.map(ratkaise(_, this.kosken))
      (ratkaise(k, kumppanin), ratkaistut) match {
        case (_, bs) if bs.size == 1 => vertaa(k, kosken.head)
        case (ListSchema(a), bs) if bs.forall(_.isInstanceOf[ListSchema]) => vertaaUseaan(a, bs.map(_.asInstanceOf[ListSchema].itemSchema))
        case (a: ClassSchema, bs) if bs.forall(_.isInstanceOf[SchemaWithClassName]) =>
          val vaihtoehdot = bs.flatMap {
            case u: AnyOfSchema => u.alternatives.map(ratkaise(_, this.kosken))
            case c => List(c)
          }
          if (vaihtoehdot.exists { case c: SchemaWithClassName => c.fullClassName == a.fullClassName; case _ => false }) Nil
          else parasVastine(a, vaihtoehdot)
        case (a: AnyOfSchema, _) => a.alternatives.flatMap(vertaaUseaan(_, kosken)).distinct
        case _ => kosken.map(vertaa(k, _)).minBy(_.size)
      }
    }

    private def vertaaKenttää(a: ClassSchema, p: Property, q: Property): List[String] =
      vertaa(p.schema, q.schema).map(v => if (v.startsWith(":")) s"${lyhyt(a)}.${p.key}$v" else v)

    private def tyypit(c: ClassSchema): Set[String] =
      c.properties.find(_.key == "tyyppi").toList.flatMap(_.metadata.collect { case KoodistoKoodiarvo(arvo) => arvo }).toSet

    private def vertaaLuokkia(a: ClassSchema, b: ClassSchema): List[String] = {
      val avain = (a.definitionKey, b.definitionKey)
      muisti.get(avain) match {
        case Some(tulos) => tulos
        case None =>
          muisti(avain) = Nil
          tarkistaLuokka(a, b)
          val tulos = a.properties.flatMap { p =>
            b.properties.find(_.key == p.key) match {
              case None => List(puuttuu(a, p))
              case Some(q) => tarkistaKenttä(a, p, List(q)); pakollisuus(a, p, List(q)) ++ vertaaKenttää(a, p, q)
            }
          }.distinct
          muisti(avain) = tulos
          tulos
      }
    }

    // Kosken lasketut kentät ovat aina tallennetussa JSONissa, vaikka skeema merkitsee ne valinnaisiksi, samoin
    // tietokantarivin sarakkeista lisättävät kentät.
    private val ainaTallennetussa = Set("oid", "versionumero", "aikaleima")

    private def pakollisuus(a: ClassSchema, p: Property, kosken: List[Property]): List[String] = {
      val pakollinen = !p.schema.isInstanceOf[OptionalSchema] && DefaultValue.getDefaultValue[Any](p.metadata).isEmpty
      val voiPuuttuaKoskessa = !ainaTallennetussa.contains(p.key) &&
        kosken.exists(q => q.schema.isInstanceOf[OptionalSchema] && !q.synthetic && !q.computed)
      if (pakollinen && voiPuuttuaKoskessa) List(s"${lyhyt(a)}.${p.key}: pakollinen, Koskessa valinnainen") else Nil
    }

    private def puuttuu(a: ClassSchema, p: Property): String =
      s"${lyhyt(a)}.${p.key}: ${if (p.synthetic || p.computed) "laskettu kenttä" else "ei Koskessa"}"

    private def lyhyt(c: SchemaWithClassName): String = c.fullClassName.split('.').last

    private def kuvaus(s: Schema): String = s match {
      case c: SchemaWithClassName => lyhyt(c)
      case ListSchema(_) => "lista"
      case other => other.getClass.getSimpleName
    }
  }
}

// Vertailun omien testien kumppaniskeemat.
case class VirheellinenKumppaninOppija(opiskeluoikeudet: List[VirheellinenKumppaninOpiskeluoikeus])

case class VirheellinenKumppaninOpiskeluoikeus(
  oid: Option[Int],
  alkamisPäivä: Option[LocalDate],
  arvioituPäättymispäivä: LocalDate,
  tyyppi: Koodistokoodiviite,
)

case class KelvollinenKumppaninOppija(opiskeluoikeudet: List[KelvollinenKumppaninOpiskeluoikeus])

case class KelvollinenKumppaninOpiskeluoikeus(
  oid: Option[String],
  arvioituPäättymispäivä: Option[LocalDate],
  @KoodistoKoodiarvo("lukiokoulutus")
  tyyppi: Koodistokoodiviite,
)
