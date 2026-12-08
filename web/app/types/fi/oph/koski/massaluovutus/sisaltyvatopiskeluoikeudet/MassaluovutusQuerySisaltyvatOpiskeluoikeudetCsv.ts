/**
 * Palauttaa muiden oppilaitosten opiskeluoikeudet, jotka on merkitty sisältyviksi (kenttä sisältyyOpiskeluoikeuteen) organisaation tai sen alaorganisaatioiden opiskeluoikeuksiin. Täydentää organisaationOpiskeluoikeudet-kyselyä: sisältyvyys on merkitty vain sisältyvään opiskeluoikeuteen, joten sisältävän opiskeluoikeuden oppilaitos ei muuten näe, mitkä muualle kirjatut opiskeluoikeudet on liitetty sen omiin opiskeluoikeuksiin.
 * Hakuehdot kohdistuvat palautettaviin eli sisältyviin opiskeluoikeuksiin, eivät organisaation omiin sisältäviin opiskeluoikeuksiin. Opiskeluoikeus palautetaan vain, jos sen sisältävä opiskeluoikeus on olemassa eikä sitä ole mitätöity. Kunkin palautetun opiskeluoikeuden kenttä sisältyyOpiskeluoikeuteen kertoo, mihin organisaation opiskeluoikeuteen se on liitetty. Jos sisältyvyys poistetaan, sisältyvä opiskeluoikeus liitetään toiseen opiskeluoikeuteen tai sisältävä opiskeluoikeus mitätöidään, opiskeluoikeus jää pois kyselyn tuloksista. Poistumisesta ei tule erillistä tietoa, eikä se näy muuttunutJälkeen-ehdolla haettaessa.
 * Kysely on käytettävissä samoilla käyttöoikeuksilla kuin organisaationOpiskeluoikeudet: käyttäjällä on oltava lukuoikeus kyselyn organisaatioon sekä luottamuksellisten tietojen lukuoikeus samaan organisaatioon. Palautettavat koulutusmuodot rajautuvat käyttäjän koulutusmuotokohtaisiin käyttöoikeuksiin.
 * Tulostiedostot vastaavat organisaationOpiskeluoikeudet-kyselyn csv-muotoa: tiedostojen skeema vastaa KOSKI-raportointikannan skeemaa, ja id-kentät ovat kyselykohtaisia. Kenttä sisaltyy_opiskeluoikeuteen_oid kertoo, mihin organisaation opiskeluoikeuteen opiskeluoikeus on liitetty. Tiedostoa ei luoda, jos se jää sisällöltään tyhjäksi.
 * Jos tulostiedosto on liian iso (n. 5 gigatavua), kysely epäonnistuu. Tee silloin kysely lyhyemmälle aikavälille tai käytä formaattia text/x-csv-partition, jolloin tiedostot jaetaan useampaan palaseen ja tiedostonimissä on mukana palasen numero. Otsikkorivi on vain ensimmäisessä palasessa, joten palaset voi yhdistää sellaisinaan peräkkäin.
 * <ul><li>opiskeluoikeus.csv (<a href="https://db-documentation.testiopintopolku.fi/koski-raportointikanta/tables/r_opiskeluoikeus.html">Opiskeluoikeudet</a>)</li>
<li>paatason_suoritus.csv (<a href="https://db-documentation.testiopintopolku.fi/koski-raportointikanta/tables/r_paatason_suoritus.html">Päätason suoritukset</a>)</li>
<li>osasuoritus.csv (<a href="https://db-documentation.testiopintopolku.fi/koski-raportointikanta/tables/r_osasuoritus.html">Osasuoritukset</a>)</li>
<li>opiskeluoikeus_aikajakso.csv (<a href="https://db-documentation.testiopintopolku.fi/koski-raportointikanta/tables/r_opiskeluoikeus_aikajakso.html">Opiskeluoikeuksien aikajaksot</a>)</li>
<li>esiopetus_opiskeluoik_aikajakso.csv (<a href="https://db-documentation.testiopintopolku.fi/koski-raportointikanta/tables/esiopetus_opiskeluoik_aikajakso.html">Esiopetuksen opiskeluoikeuksien aikajaksot</a>)</li>
<li>mitatoity_opiskeluoikeus.csv (<a href="https://db-documentation.testiopintopolku.fi/koski-raportointikanta/tables/r_mitatoitu_opiskeluoikeus.html">Mitätöidyt opiskeluoikeudet</a>)</li></ul>
 * 
 * @see `fi.oph.koski.massaluovutus.sisaltyvatopiskeluoikeudet.MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv`
 */
export type MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv = {
  $class: 'fi.oph.koski.massaluovutus.sisaltyvatopiskeluoikeudet.MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv'
  alkanutViimeistään?: string
  muuttunutJälkeen?: string
  mitätöidyt?: boolean
  päättynytViimeistään?: string
  alkanutAikaisintaan: string
  eiPäättymispäivää?: boolean
  päättynytAikaisintaan?: string
  type: 'sisaltyvatOpiskeluoikeudet'
  eiOsasuorituksia?: boolean
  eiAikajaksoja?: boolean
  organisaatioOid?: string
  koulutusmuoto?:
    | 'ibtutkinto'
    | 'europeanschoolofhelsinki'
    | 'ammatillinenkoulutus'
    | 'perusopetuksenlisaopetus'
    | 'lukiokoulutus'
    | 'perusopetukseenvalmistavaopetus'
    | 'internationalschool'
    | 'luva'
    | 'tuva'
    | 'esiopetus'
    | 'perusopetus'
    | 'muukuinsaanneltykoulutus'
    | 'ebtutkinto'
    | 'taiteenperusopetus'
    | 'diatutkinto'
    | 'korkeakoulutus'
    | 'vapaansivistystyonkoulutus'
    | 'aikuistenperusopetus'
  format: 'text/csv' | 'text/x-csv-partition'
}

export const MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv = (o: {
  alkanutViimeistään?: string
  muuttunutJälkeen?: string
  mitätöidyt?: boolean
  päättynytViimeistään?: string
  alkanutAikaisintaan: string
  eiPäättymispäivää?: boolean
  päättynytAikaisintaan?: string
  type?: 'sisaltyvatOpiskeluoikeudet'
  eiOsasuorituksia?: boolean
  eiAikajaksoja?: boolean
  organisaatioOid?: string
  koulutusmuoto?:
    | 'ibtutkinto'
    | 'europeanschoolofhelsinki'
    | 'ammatillinenkoulutus'
    | 'perusopetuksenlisaopetus'
    | 'lukiokoulutus'
    | 'perusopetukseenvalmistavaopetus'
    | 'internationalschool'
    | 'luva'
    | 'tuva'
    | 'esiopetus'
    | 'perusopetus'
    | 'muukuinsaanneltykoulutus'
    | 'ebtutkinto'
    | 'taiteenperusopetus'
    | 'diatutkinto'
    | 'korkeakoulutus'
    | 'vapaansivistystyonkoulutus'
    | 'aikuistenperusopetus'
  format: 'text/csv' | 'text/x-csv-partition'
}): MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv => ({
  type: 'sisaltyvatOpiskeluoikeudet',
  $class:
    'fi.oph.koski.massaluovutus.sisaltyvatopiskeluoikeudet.MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv',
  ...o
})

MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv.className =
  'fi.oph.koski.massaluovutus.sisaltyvatopiskeluoikeudet.MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv' as const

export const isMassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv = (
  a: any
): a is MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv =>
  a?.$class ===
  'fi.oph.koski.massaluovutus.sisaltyvatopiskeluoikeudet.MassaluovutusQuerySisaltyvatOpiskeluoikeudetCsv'
