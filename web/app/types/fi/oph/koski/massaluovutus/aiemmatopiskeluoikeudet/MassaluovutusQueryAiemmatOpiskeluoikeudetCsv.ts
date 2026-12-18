/**
 * Oppilaitos saa siirtymä- ja nivelvaiheessa olevien uusien opiskelijoidensa aiemmat opinnot muilta koulutuksen järjestäjiltä.
 * Palauttaa annettujen, oppilaitoksen nykyisten opiskelijoiden kaikki esi-, perus-, perusopetukseen valmistavan, ammatillisen, lukio-, TUVA-, IB-, EB-, DIA-, International School- ja European School of Helsinki -koulutuksen opiskeluoikeudet: aiemmat, nykyiset ja tulevat, sekä muiden organisaatioiden että oppilaitoksen omat.
 * Oppijat annetaan henkilötunnuksina tai oppijanumeroina. Jokaisen annetun oppijan on oltava oppilaitoksen nykyinen opiskelija ja alle 18-vuotias tai kyselyn tekovuonna 18 vuotta täyttävä, muuten koko kysely hylätään ja vastaus kertoo, mitkä oppijat eivät täytä ehtoja. Nykyinen opiskelija on oppija, jolla on kyselyn oppilaitoksessa päättymätön, myös vasta tulevaisuudessa alkava, jonkin näistä koulutusmuodoista opiskeluoikeus. Kysely tehdään aina yhdelle oppilaitokselle.
 * Esiopetustasoiset tiedot eli esiopetuksen opiskeluoikeudet sekä International Schoolin explorer-vuosiluokka ja Helsingin eurooppalaisen koulun nursery-vuosiluokat palautetaan vain, jos oppija on kyselyn oppilaitoksessa esi- tai perusopetustasoinen (myös perusopetukseen valmistavan opetuksen) opiskelija. International Schoolissa ja eurooppalaisessa koulussa taso päätellään nykyisen opiskeluoikeuden uusimmasta vuosiluokasta: PYP ja MYP 6–9 sekä nursery, primary ja S1–S4 ovat perusopetustasoa, MYP 10, Diploma ja S5–S7 toista astetta. Oppilaitoksen omaa nykyistä opiskeluoikeutta ei karsita.
 * Kysely on käytettävissä palvelukäyttäjälle, jolla on kyselyn oppilaitoksessa lukuoikeus ja AIEMMAT_OPISKELUOIKEUDET-käyttöoikeus, sekä Opetushallituksen pääkäyttäjälle. Palautettavat koulutusmuodot eivät riipu käyttäjän omista koulutusmuotokohtaisista käyttöoikeuksista, vaan ainoastaan tästä roolista. Arkaluontoiset tiedot palautetaan aina. Skeemassa HiddenFromAiemmatOpiskeluoikeudet-merkinnällä varustetut kentät (esim. vankilaopetuksessa ja käyttäytymisenArvio), vanhentuneiksi (Deprecated) merkityt kentät sekä RedundantData-merkityt kentät, joita KOSKI ei tallenna, jätetään pois.
 * Tulostiedostot ovat organisaationOpiskeluoikeudet-kyselyn csv-muotoisia raportointikannan tiedostoja koko kyselylle, ja id-kentät ovat kyselykohtaisia. Niistä on jätetty pois sarakkeet, joiden tiedot tulevat pois jätettävistä kentistä, ja data-sarakkeiden json on karsittu samoin kuin json-muodossa. Lisäksi tiedosto henkilo.csv kertoo kunkin oppijan henkilötiedot, joilla annetut henkilötunnukset voi yhdistää muiden tiedostojen oppija_master_oid-sarakkeeseen. Tiedostoa ei luoda, jos se jää sisällöltään tyhjäksi.
 * <ul><li>henkilo.csv (oppijan henkilötiedot: oppija_oid, hetu, syntymaaika, etunimet, kutsumanimi, sukunimi, aidinkieli, kansalaisuus, turvakielto ja linkitetyt_oidit puolipisteellä eroteltuina)</li>
<li>opiskeluoikeus.csv (<a href="https://db-documentation.testiopintopolku.fi/koski-raportointikanta/tables/r_opiskeluoikeus.html">Opiskeluoikeudet</a>)</li>
<li>paatason_suoritus.csv (<a href="https://db-documentation.testiopintopolku.fi/koski-raportointikanta/tables/r_paatason_suoritus.html">Päätason suoritukset</a>)</li>
<li>osasuoritus.csv (<a href="https://db-documentation.testiopintopolku.fi/koski-raportointikanta/tables/r_osasuoritus.html">Osasuoritukset</a>)</li>
<li>opiskeluoikeus_aikajakso.csv (<a href="https://db-documentation.testiopintopolku.fi/koski-raportointikanta/tables/r_opiskeluoikeus_aikajakso.html">Opiskeluoikeuksien aikajaksot</a>)</li>
<li>esiopetus_opiskeluoik_aikajakso.csv (<a href="https://db-documentation.testiopintopolku.fi/koski-raportointikanta/tables/esiopetus_opiskeluoik_aikajakso.html">Esiopetuksen opiskeluoikeuksien aikajaksot</a>)</li></ul>
 * 
 * @see `fi.oph.koski.massaluovutus.aiemmatopiskeluoikeudet.MassaluovutusQueryAiemmatOpiskeluoikeudetCsv`
 */
export type MassaluovutusQueryAiemmatOpiskeluoikeudetCsv = {
  $class: 'fi.oph.koski.massaluovutus.aiemmatopiskeluoikeudet.MassaluovutusQueryAiemmatOpiskeluoikeudetCsv'
  hetut?: Array<string>
  oppijaOidit?: Array<string>
  type: 'aiemmatOpiskeluoikeudet'
  eiOsasuorituksia?: boolean
  eiAikajaksoja?: boolean
  organisaatioOid: string
  koulutusmuoto?: Array<string>
  format: 'text/csv'
}

export const MassaluovutusQueryAiemmatOpiskeluoikeudetCsv = (o: {
  hetut?: Array<string>
  oppijaOidit?: Array<string>
  type?: 'aiemmatOpiskeluoikeudet'
  eiOsasuorituksia?: boolean
  eiAikajaksoja?: boolean
  organisaatioOid: string
  koulutusmuoto?: Array<string>
  format?: 'text/csv'
}): MassaluovutusQueryAiemmatOpiskeluoikeudetCsv => ({
  type: 'aiemmatOpiskeluoikeudet',
  $class:
    'fi.oph.koski.massaluovutus.aiemmatopiskeluoikeudet.MassaluovutusQueryAiemmatOpiskeluoikeudetCsv',
  format: 'text/csv',
  ...o
})

MassaluovutusQueryAiemmatOpiskeluoikeudetCsv.className =
  'fi.oph.koski.massaluovutus.aiemmatopiskeluoikeudet.MassaluovutusQueryAiemmatOpiskeluoikeudetCsv' as const

export const isMassaluovutusQueryAiemmatOpiskeluoikeudetCsv = (
  a: any
): a is MassaluovutusQueryAiemmatOpiskeluoikeudetCsv =>
  a?.$class ===
  'fi.oph.koski.massaluovutus.aiemmatopiskeluoikeudet.MassaluovutusQueryAiemmatOpiskeluoikeudetCsv'
