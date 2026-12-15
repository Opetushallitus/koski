/**
 * Oppilaitos saa siirtymä- ja nivelvaiheessa olevien uusien opiskelijoidensa aiemmat opinnot muilta koulutuksen järjestäjiltä.
 * Palauttaa annettujen, oppilaitoksen nykyisten opiskelijoiden kaikki esi-, perus-, perusopetukseen valmistavan, ammatillisen, lukio-, TUVA-, IB-, EB-, DIA-, International School- ja European School of Helsinki -koulutuksen opiskeluoikeudet: aiemmat, nykyiset ja tulevat, sekä muiden organisaatioiden että oppilaitoksen omat.
 * Oppijat annetaan henkilötunnuksina tai oppijanumeroina. Jokaisen annetun oppijan on oltava oppilaitoksen nykyinen opiskelija ja alle 18-vuotias tai kyselyn tekovuonna 18 vuotta täyttävä, muuten koko kysely hylätään ja vastaus kertoo, mitkä oppijat eivät täytä ehtoja. Nykyinen opiskelija on oppija, jolla on kyselyn oppilaitoksessa päättymätön, myös vasta tulevaisuudessa alkava, jonkin näistä koulutusmuodoista opiskeluoikeus. Kysely tehdään aina yhdelle oppilaitokselle.
 * Esiopetustasoiset tiedot eli esiopetuksen opiskeluoikeudet sekä International Schoolin explorer-vuosiluokka ja Helsingin eurooppalaisen koulun nursery-vuosiluokat palautetaan vain, jos oppija on kyselyn oppilaitoksessa esi- tai perusopetustasoinen (myös perusopetukseen valmistavan opetuksen) opiskelija. International Schoolissa ja eurooppalaisessa koulussa taso päätellään nykyisen opiskeluoikeuden uusimmasta vuosiluokasta: PYP ja MYP 6–9 sekä nursery, primary ja S1–S4 ovat perusopetustasoa, MYP 10, Diploma ja S5–S7 toista astetta. Oppilaitoksen omaa nykyistä opiskeluoikeutta ei karsita.
 * Kysely on käytettävissä palvelukäyttäjälle, jolla on kyselyn oppilaitoksessa lukuoikeus ja AIEMMAT_OPISKELUOIKEUDET-käyttöoikeus, sekä Opetushallituksen pääkäyttäjälle. Palautettavat koulutusmuodot eivät riipu käyttäjän omista koulutusmuotokohtaisista käyttöoikeuksista, vaan ainoastaan tästä roolista. Arkaluontoiset tiedot palautetaan aina. Skeemassa HiddenFromAiemmatOpiskeluoikeudet-merkinnällä varustetut kentät (esim. vankilaopetuksessa ja käyttäytymisenArvio), vanhentuneiksi (Deprecated) merkityt kentät sekä RedundantData-merkityt kentät, joita KOSKI ei tallenna, jätetään pois.
 * Tulostiedostot vastaavat organisaationOpiskeluoikeudet-kyselyn json-muotoa: yksi tiedosto oppijaa kohden. Vastauksen skeema, josta on karsittu muut koulutusmuodot sekä pois jätettävät kentät, on saatavana <a href="/koski/json-schema-viewer/?schema=aiemmat-opiskeluoikeudet-result.json">täältä.</a>
 *
 * @see `fi.oph.koski.massaluovutus.aiemmatopiskeluoikeudet.MassaluovutusQueryAiemmatOpiskeluoikeudetJson`
 */
export type MassaluovutusQueryAiemmatOpiskeluoikeudetJson = {
  $class: 'fi.oph.koski.massaluovutus.aiemmatopiskeluoikeudet.MassaluovutusQueryAiemmatOpiskeluoikeudetJson'
  hetut?: Array<string>
  oppijaOidit?: Array<string>
  type: 'aiemmatOpiskeluoikeudet'
  organisaatioOid: string
  koulutusmuoto?: Array<string>
  format: 'application/json'
}

export const MassaluovutusQueryAiemmatOpiskeluoikeudetJson = (o: {
  hetut?: Array<string>
  oppijaOidit?: Array<string>
  type?: 'aiemmatOpiskeluoikeudet'
  organisaatioOid: string
  koulutusmuoto?: Array<string>
  format?: 'application/json'
}): MassaluovutusQueryAiemmatOpiskeluoikeudetJson => ({
  type: 'aiemmatOpiskeluoikeudet',
  $class:
    'fi.oph.koski.massaluovutus.aiemmatopiskeluoikeudet.MassaluovutusQueryAiemmatOpiskeluoikeudetJson',
  format: 'application/json',
  ...o
})

MassaluovutusQueryAiemmatOpiskeluoikeudetJson.className =
  'fi.oph.koski.massaluovutus.aiemmatopiskeluoikeudet.MassaluovutusQueryAiemmatOpiskeluoikeudetJson' as const

export const isMassaluovutusQueryAiemmatOpiskeluoikeudetJson = (
  a: any
): a is MassaluovutusQueryAiemmatOpiskeluoikeudetJson =>
  a?.$class ===
  'fi.oph.koski.massaluovutus.aiemmatopiskeluoikeudet.MassaluovutusQueryAiemmatOpiskeluoikeudetJson'
