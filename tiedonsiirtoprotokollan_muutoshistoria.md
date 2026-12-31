# 31.12.2026

- Ahvenanmaan perusopetus (`ahvenanmaanperusopetus`) on otettu käyttöön tuotannossa. Tallentaa voi vuosiluokan suorituksia (`ahvenanmaanperusopetuksenvuosiluokka`), oppimäärän suorituksia (`ahvenanmaanperusopetuksenoppimaara`) ja muiden kuin oppivelvollisten oppimäärän suorituksia (`ahvenanmaanperusopetuksenoppimaaraaikuiset`). Ahvenanmaan ammatillinen koulutus (`ahvenanmaanammatillinenkoulutus`) ei ole vielä käytössä tuotannossa.

# 23.12.2026

- Korjattu JSON-skeemoihin kellonajan sisältävien kenttien (esim. `aikaleima`) formaatti. Aiemmin formaattina oli virheellisesti `date`. Siirrettävä data ei muutu.
  - Kentät, joissa ei ole aikavyöhykettä (esim. `2026-10-15T11:08:22.525683`), ovat nyt formaattia [`date-time-local`](https://spec.openapis.org/registry/format/date-time-local.html). Se ei kuulu JSON Scheman vakioformaatteihin, joten validaattorista riippuen se voi olla tarpeen sallia erikseen.
  - Kentät, joissa on aikavyöhyke, ovat nyt formaattia `date-time`.
- Ahvenanmaan perusopetuksen (`ahvenanmaanperusopetus`) muiden kuin oppivelvollisten oppimäärän suorituksen (`ahvenanmaanperusopetuksenoppimaaraaikuiset`) osasuorituksina sallitaan enää oppiaineita (`ahvenanmaanperusopetuksenoppiaine`), ei toiminta-alueita (`ahvenanmaanperusopetuksentoimintaalue`). Oppivelvollisten oppimäärä ja vuosiluokat eivät muutu. Ei vielä käytössä tuotannossa.

# 22.12.2026

- Ahvenanmaan perusopetuksen (`ahvenanmaanperusopetus`) toiminta-alueen suorituksen (`ahvenanmaanperusopetuksentoimintaalue`) koulutusmoduulista poistettu kenttä `laajuus`. Oppiaineiden `laajuus` ja manner-Suomen perusopetuksen kentät eivät muutu. Ei vielä käytössä tuotannossa.

# 21.12.2026

- Ahvenanmaan ammatillisen koulutuksen (`ahvenanmaanammatillinenkoulutus`) opiskeluoikeuden lisätiedoista poistettu kenttä `koulutusvienti`. Manner-Suomen ammatillisen koulutuksen ja TUVA-koulutuksen kentät eivät muutu. Ei vielä käytössä tuotannossa.

# 15.12.2026

- IB Diploman (IBO) suoritukselle (`ibdiplomaibo`) lisätty kenttä `retake`, joka kertoo, sisältyykö diplomaan korotuksia tai uusintoja.
- IB Diploman (IBO) suorituksen kenttä `combinedGrade` nimetty uudelleen `corePoints`.
- IB Diploman (IBO) additional subject -oppiaineille lisätty oma osasuorituksen tyyppi `ibdiplomaniboadditionalsubject`, ja oppiaineen suorituksen kenttä `additionalSubject` poistettu.

# 7.12.2026

- Ahvenanmaan ammatillisen koulutuksen (`ahvenanmaanammatillinenkoulutus`) lukio-opinnoille (`ammatillinenlukionopintoja`) lisätty oma rakenne (Lukion oppiaineen tai lukion kurssin suoritus (Ahvenanmaa)), jonka koulutusmoduulilla ei ole perusteen diaarinumeroa (`perusteenDiaarinumero`), koska Ahvenanmaan lukio-opinnot eivät noudata manner-Suomen lukion perusteita. Siksi myös Ahvenanmaan yhteisten tutkinnon osien osa-alueita, lukio-opintoja tai muita jatko-opintovalmiuksia tukevia opintoja sisältävillä tutkinnon osilla on skeemassa oma rakenne; niiden kentät ja koodiarvot ovat samat kuin manner-Suomessa. Manner-Suomen rakenteet eivät muutu. Ei vielä käytössä tuotannossa.

# 27.11.2026

- Lisätty uusi opiskeluoikeuden tyyppi `ibdiplomaibo` (IB Diploma IBO) päätason suorituksella `ibdiplomaibo` ja osasuorituksilla `ibdiplomanibooppiaine` ja `ibdiplomanibocore`. Se kuvaa IBO:n myöntämää IB-tutkintoa erotuksena oppilaitosten tallentamasta IB-koulutuksesta (`ibtutkinto`). Opiskeluoikeudet tuodaan Koskeen IBO:n IBIS-järjestelmän tulostiedostosta, ja niiden tallennus on rajattu Opetushallituksen pääkäyttäjille. Opiskeluoikeuden oppilaitoksena ja koulutustoimijana on IBO.

# 19.11.2026

- Skeeman JSON-muodossa kentän `koodisto`-avain on nyt taulukko, jos kentän arvo voi tulla useammasta koodistosta (esim. `["arviointiasteikkoammatillinenhyvaksyttyhylatty", "arviointiasteikkoammatillinent1k3"]`). Aiemmin avaimessa näkyi vain yksi koodistoista. Yhden koodiston kentissä arvo on edelleen merkkijono. Siirrettävä data ei muutu.

# 17.11.2026

- Vapaan sivistystyön vapaatavoitteisen koulutuksen (`vstvapaatavoitteinenkoulutus`) opiskeluoikeusjaksoille sallitaan uutena tilana `lasna` ja osaamismerkin (`vstosaamismerkki`) opiskeluoikeusjaksoille tilat `lasna` ja `keskeytynyt`. Opiskeluoikeudelle voi siten siirtää päättymispäivästä erillisen alkamispäivän, ja se voi päättyä ilman suoritusta. Aiemmin opiskeluoikeus alkoi ja päättyi samana päivänä, koska ainoat sallitut tilat olivat päättäviä.
  - Uudet tilat voi siirtää vasta 1.1.2027 alkaen ja vain opiskeluoikeudelle, joka on päättynyt 1.1.2027 tai sen jälkeen tai on edelleen voimassa. Läsnä-jakson alkupäivä saa kuitenkin olla ennen 1.1.2027.
  - Opiskeluoikeus voi olla tyhjä: se voi jäädä tilaan `lasna` tai päättyä tilaan `keskeytynyt` ilman arviointia, vahvistusta tai osasuorituksia, myös lähdejärjestelmästä siirrettäessä. Tilaan `hyvaksytystisuoritettu` päättyvällä opiskeluoikeudella on oltava vahvistettu päätason suoritus.
  - Ennen 1.1.2027 päättyneet opiskeluoikeudet validoidaan aiempien sääntöjen mukaan.
- Lisätty ensimmäinen luonnos Ahvenanmaan ammatillisen koulutuksen skeemasta (TOR-2837). Uusi opiskeluoikeustyyppi `ahvenanmaanammatillinenkoulutus`, haarautettu manner-Suomen ammatillisen koulutuksen skeemasta. Päätason suorituksina ammatillisen tutkinnon suoritus (`ahvenanmaanammatillinentutkinto`) ja ammatillisen tutkinnon osa/osia (`ahvenanmaanammatillinentutkintoosittainen`). Osasuoritukset ovat samat kuin manner-Suomen ammatillisen tutkinnon ja ammatillisen tutkinnon osa/osia -suorituksilla; manner-Suomen osa/osia-osasuoritukset ja niiden `korotettu`-kenttä sallitaan siksi myös päätason suorituksen tyypillä `ahvenanmaanammatillinentutkintoosittainen`. Ei vielä käytössä tuotannossa.

# 12.11.2026

- Perusopetuksen (`perusopetuksenvuosiluokka`) ja Ahvenanmaan perusopetuksen (`ahvenanmaanperusopetuksenvuosiluokka`) vuosiluokan suorituksen koulutusmoduulin `tunniste` hyväksyy vain `perusopetuksenluokkaaste`-koodiston koodeja. Skeema salli aiemmin virheellisesti myös `koulutus`-koodiston, ja skeeman dokumentaatiossa koodistoksi oli merkitty `koulutus`.

# 14.9.2026

- Ahvenanmaan perusopetuksen opiskeluoikeuden lisätietoihin lisätty vapaaehtoinen `alkuvaihe`-kenttä (aikajakso), jolla ilmaistaan muiden kuin oppivelvollisten alkuvaiheen (Inledningsskedet) opintojen ajanjakso.
- Muiden kuin oppivelvollisten oppimäärän suorituksen (`ahvenanmaanperusopetuksenoppimaaraaikuiset`) `alkamispäivä` kuvaa päättövaiheen alkamispäivää.

# 31.8.2026

- Korjattu korkeakoulun opiskeluoikeuden tilan käsittely Virta-datassa: tilakoodi 7 ("päättynyt yhden opiskeluoikeuden säännöksen johdosta") aiheutti aiemmin virheen, jonka seurauksena oppijan Virta-tiedot puuttuivat kokonaan Koskesta saatavista tiedoista.

# 27.8.2026

- Ahvenanmaan perusopetuksen opiskeluoikeuteen lisätty uusi päätason suoritus `ahvenanmaanperusopetuksenoppimaaraaikuiset` (Ahvenanmaan perusopetuksen oppimäärän suoritus muille kuin oppivelvollisille). Suoritus vastaa rakenteeltaan oppivelvollisten oppimäärän suoritusta, mutta sillä on lisäksi `alkamispäivä`-kenttä, koska näillä opiskeluoikeuksilla ei ole vuosiluokan suorituksia.

# 24.8.2026

- Korkeakoulun opiskeluoikeuksiin luetaan Virta-datasta joukko uusia tietoja, joita ei aiemmin tuotu Koskeen. Kaikki kentät ovat vapaaehtoisia eikä niitä siirretä Koskeen, vaan ne luetaan Virrasta.
  - Opintojakson suoritukselle `opinnäytetyö`, joka kertoo onko suoritus opinnäytetyö.
  - Opintojakson suoritukselle `laji` (Virran opintosuorituksen laji). Arvolla `3` ("ei huomioitava") merkitty suoritus on Virran väliaikainen kirjaus myöhemmin syntyvästä suorituksesta, ja sen laajuus sisältyy jo ylemmän tason suoritukseen. Kenttä on tarkoitettu siihen, ettei tällaisia suorituksia lasketa opintopisteisiin kahteen kertaan. Kenttää ei näytetä käyttöliittymissä.
  - Opintojakson suoritukselle `lähdeorganisaatio`, eli organisaatio josta suoritus on hyväksiluettu. Sisältää Virran organisaatiokoodin ja, jos koodi on oppilaitosnumero, ratkaistun oppilaitoksen. Koodi voi olla myös `UK` (ulkomainen korkeakoulu), `UM` (ulkomainen muu oppilaitos) tai `99` (muu oppilaitos), jolloin oppilaitosta ei ole. Kenttää ei näytetä käyttöliittymissä.
  - Tutkinnon ja opintojakson suoritukselle `lisätieto` (Virran julkinen lisätieto). Kenttää ei serialisoida Kosken vastauksiin lainkaan eikä se näy tietomallin skeemassa; se välitetään ainoastaan Kelan luovutusrajapinnan omassa skeemassa.
  - Tutkinnon ja opintojakson koulutusmoduuliin `koulutusala`. Koodisto määräytyy Virran versio-attribuutin mukaan, joten kentässä on erilliset alakentät luokituksille `opintoalaoph1995`, `okmohjauksenala` ja `koulutusalaoph2002`.
  - Lukukausi-ilmoittautumiselle `ilmoittautumispäivä`.
  - Tutkinnon ja muun korkeakoulun suoritukselle `vaadittuLaajuus`.
  - Tutkinnon suoritukselle `liittyvätOpiskeluoikeudet`, joka viittaa opiskeluoikeuksiin joihin tämä opiskeluoikeus antaa mahdollisuuden jatkaa (esimerkiksi kandidaatin oikeudesta maisterin oikeuteen). Korkeakoulun opiskeluoikeudella ei ole oidia, joten viittaus käyttää tunnisteena lähdejärjestelmän id:tä.
  - Opiskeluoikeuden lisätietoihin `koulutusala`, `siirtoOpiskelija`, `rahoituslähdeJaksot` ja `liikkuvuusjaksot`. Rahoituslähde on merkitty salassa pidettäväksi.
- Korjattu virhe, jossa Virran opiskeluoikeuden tai opintosuorituksen ei-numeerinen luokittelutieto keskeytti koko oppijan tietojen konversion. Tuntematon arvo ohitetaan nyt.

# 21.7.2026

- Nuorten perusopetuksen opiskeluoikeuden lisätietoihin lisätty vapaaehtoinen `yhdysluokka`-kenttä (aikajaksojen lista), jolla ilmaistaan ajanjaksot, joina oppilas opiskelee yhdysluokassa.

# 17.7.2026

- DIA-tutkinnon opiskeluoikeudessa laajuusyksikkönä voi käyttää opintopistettä 1.8.2026 tai myöhemmin alkaneissa opiskeluoikeuksissa. Aiemmin alkaneissa opiskeluoikeuksissa käytetään vuosiviikkotuntia.
- DIA-tutkinnon tutkintovaiheen osasuorituksen osasuoritukselle lisätty vapaaehtoinen `tunnustettu`-kenttä, jolla voidaan ilmaista, että osasuorituksen osasuoritus on tunnustettu.

# 7.7.2026

- Lisätty OmaData OAuth2 -rajapinnan opiskeluoikeuspakettien `oppilaitos`-rakenteeseen `oppilaitostyyppi`-kenttä. Kenttä palautetaan rajapinnan vastauksissa oppilaitoksille ja tieto haetaan Organisaatiopalvelusta; kenttää ei siirretä Koskeen syöttörajapinnoissa eikä sitä palauteta toimipisteille.

# 3.6.2026

- Lisätty uusi rahoitusmuoto tilauskoulutus ammatillisen koulutuksen opiskeluoikeuksille.

# 18.5.2026

- Lisätty DIA-tutkinnon ja International School of Helsinki -opiskeluoikeuksiin uusi rahoitusmuoto 16, lukuvuosimaksu.

# 7.5.2026

- Ahvenanmaan perusopetuksen (TOR-2587) wiring: tyypin rekisteröinti, koodistofixturet, esimerkkioppija, ePerusteet-validoinnin ohitus. Tallennettavissa dev/QA-ympäristöissä; tuotannossa estetty `features.disabledPäätasonSuoritusLuokat`-konfiguraatiolla.

# 5.5.2026

- Lisätty ensimmäinen luonnos Ahvenanmaan perusopetuksen skeemasta (TOR-2587). Uusi opiskeluoikeustyyppi `ahvenanmaanperusopetus`, haarautettu manner-Suomen perusopetuksen skeemasta. Ei vielä tallennuskelpoinen; koodistot ja validointi puuttuvat.

# 28.4.2026

- Lisätty International School -opiskeluoikeuteen vapaaehtoinen `iboTunniste`-kenttä (Option[String]), jolla voidaan tallentaa opiskelijan tunniste IBO:n järjestelmässä.

# 20.4.2026

- Lisätty lukion ja ammatillisen opiskeluoikeuksiin uusi rahoitusmuoto 16, lukuvuosimaksu.

# 2.4.2026

- Lisätty IB-tutkinnon opiskeluoikeuteen vapaaehtoinen `iboTunniste`-kenttä (Option[String]), jolla voidaan tallentaa opiskelijan tunniste IBO:n järjestelmässä.

# 18.2.2026

- Kielitutkintojen opiskeluoikeuksia ei voi enää katsella oppilaitostunnuksilla, ellei niille ole erikseen määritelty oikeutta kielitutkintoihin.

## 16.2.2025

Kelan tietomalliin lisätty esiopetus sekä uudet perusopetuksen lisätiedot.

## 4.2.2026

- Tunnustettu-rakenne lisättu IB-kurssin suorituksiin.
- Perusopetuksen opiskeluoikeuden lisätietoihin lisätty valmistavanLisäopetus-kenttä (Option[List[Aikajakso]]), jolla voidaan ilmoittaa perusopetukseen valmistavan opetuksen lisäopetuksen aikajaksot.

## 29.1.2026

- Lisätty korkeakoulun tutkinnon ja opintojakson suorituksille kenttä `hyväksilukupäivä`, joka kertoo päivämäärän, jolloin suoritus on hyväksiluettu. Tieto luetaan Virta-datasta.
- Korjattu `suorituskieli`-kentän parsinta korkeakoulututkinnon suoritukselle Virta-datasta.

## 14.1.2026

Ammatillisen tutkinnon osasuoritusten AmmatillisenTutkinnonViestintäJaVuorovaikutusKielivalinnalla annotaatioihin lisätty VVAI26, VVVK26, ja VVTK26

## 30.10.2025

Poistettu ammatillinen tutkinnon osa/osia useammasta tutkinnosta tietomallista seuraavat kentät: järjestämismuodot,
työssäoppimisjaksot, tutkintonimike, toinenTutkintonimike, osaamisala, toinenOsaamisala, keskiarvo ja keskiarvo Sisältää Mukautettuja Arvosanoja.

Osasuorituksista korotettu ja osasuoritusten näyttöjen tiedoista työssäoppimisenyhteydessä ja haluaaTodistuksen

## 22.9.2025

- Lisätty aloituspäivä valtionhallinnon kielitutkinnon kielitaitojen suorituksille.

## 19.9.2025

- Rajoitettu ammatillisen tutkinnon osan/osien useasta tutkinnosta suoritustapaa vain reformiin.
- Rajoitettu ammatillisen tutkinnon osan/osien useasta tutkinnosta tutkinnon osien ryhmät vain yhteisiin tai ammatillisen tutkinnon osiin.
- Poistettu vahvistettu-rakenne ammatillisen tutkinnon osan/osien useasta tutkinnosta osasuorituksilta.

## 3.9.2025

- nuorten peerusopetuksessa "toiminta alueittain opiskelu" ja "tavoitekokonaisuuksittain opiskelu" merkitty salassa pidettäväksi

## 2.9.2025

- Lisätty uusi ammatillisen opiskeluoikeuden päätason suoritus: ammatillisen tutkinnon osa/osia useasta tutkinnosta

## 27.8.2025

- Lukion IBDPcore kursseille lisätty oma luokka joka sallii vain opintopisteet laajuutena

## 19.8.2025

- Salli valtionhallinnon kielitutkinnon erinomaisen tason siirto ilman oppilaitosta

## 11.8.2025

- Perusopetuksen lisätietojen vuosiluokkiin sitoutumaton opetus kenttä muutettu valinnaiseksi

## 16.7.2025

- Suoritettujen lukiodiplomien arvosanat ja tunnistetiedot lisätty lukion päätason suoritukselle
- Perusopetuksen opiskeluoikeudelle lisätty lisätieto tavoitekokonaisuuksittain opiskelu
- Perusopetuksen vuosiluokan suorituksen osasuoritukselle lisätty kenttä luokkaAste

## 4.7.2025

- IB-tutkinnon opiskeluoikeuden päätason suoritusten poistaminen on mahdollistettu.
  - Jatkossa IB-tutkinnon opiskeluoikeuden päivityksissä rajapintojen kautta tulee lähettää aina kaikki opiskeluoikeuteen kuuluvat päätason suoritukset, tai puuttuva suoritus tulkitaan poistetuksi.
- IB-tutkinnon DP Core-suoritusten laajuudet muutettiin sallimaan vain opintopisteiden syöttämistä.
  - Extended Essayn osalta laajuudet ilmoitetaan aineen tiedoissa.
  - Theory of Knowledge -koulutusmoduulille lisätty valinnainen laajuus-kenttä.
- Poistettiin duplikaatit pakollinen-kentät IB-tutkinnon DP Core -suorituksen Extended Essay -koulutusmoduulilta.
  - Pakollinen-tieto siirretään koulutusmoduulin tiedoissa, duplikaatti kenttä poistettu aineiden tiedoista.

## 24.6.2025

- Muun kuin säännellyn koulutuksen suoritusten ja osasuoritusten arviointeihin sallittu kaikki arviointiasteikkomuks-koodiston koodit.

## 28.5.2025

- Lisätty ryhmä-kenttä IB-tutkinnon ja Pre-IB-opintojen suorituksille.

## 30.4.2025

- Muutos 26.3.2025 lisättyyn esi- ja perusopetuksen tietomallimuutoksiin: "tukijaksot" uudelleennimetty muotoon "tuen päätöksen jaksot"

## 9.4.2025

- Lisätty kielitutkinnon opiskeluoikeuteen valtionhallinon kielitutkinnot

## 26.3.2025

- Muutetty opettajapätevyyksiin liittyvien kenttien nimet - uudet termit ovat "opettajan pedagogiset opinnot" ja "opetettavan aineen opinnot"

## 26.3.2025

- Lisätty myöhemmin voimaantulevia muutoksia tietomalliin:
  - Esiopetus
    - Tukijaksot
    - Varhennettu oppivelvollisuus
    - Vammaisuustiedot deprekoidaan
    - Pidennetty oppivelvollisuus deprekoidaan
  - Perusopetus
    - Tukijaksot
    - Opetuksen järjestämisen vamman, sairauden tai toimintakyvyn rajoitteen perusteella
    - Opetuksen järjestäminen toiminta-alueittain
    - Oppiaineen oppimäärälle tieto "rajattu oppimäärä" - korvaa yksilöllistetyn oppimäärän
    - Vammaisuustiedot deprekoidaan
    - Pidennetty oppivelvollisuus deprekoidaan
    - Yksilöllistetty oppimäärä deprekoidaan

## 13.3.2025

- Lisätty IB-opiskeluoikeuden kursseille mahdollisuus tallentaa laajuus kurssien sijaan opintopisteinä.

## 3.3.2025

- Lisätty kielitutkinnon opiskeluoikeus ja sille yleisen kielitutkinnon päätason suoritus

## 25.2.2025

- Poistetaan maksuttomuustiedon vaatimus European School of Helsinki-opiskeluoikeuksista

## 21.2.2025

- Poistetaan maksuttomuustiedon vaatimus ammatillisen osatutkintotavoitteisista opiskeluoikeuksista

## 11.2.2025

- Jakolinkkeihin näkyville tieto yksilöllistetyistä oppiaineista ja osaamisen arvioinnin mukauttamisesta

## 11.12.2024

- Lisätty ammatillisen opiskeluoikeuden lisätietoihin uusi kenttä `siirtynytUusiinTutkinnonPerusteisiin`, joka ilmaisee opiskeluoikeuden päättymisen syyksi siirtymisen uudempiin perusteisiin.

## xx.11.2024

- Lisätty kaikille opiskeluoikeuksille uusi kenttä `lähdejärjestelmäkytkentäPurettu`, joka ilmaisee että opiskeluoikeudelta on poistettu lähdejärjestelmätunniste, jotta sitä voidaan muokata KOSKI-käyttöliittymällä.

## 6.11.2024

- Uskonnon oppimäärä (\*.osasuoritukset[].koulutusmoduuli.uskonnonOppimäärä) on deprekoitu kaikilta lukion ja perusopetuksen opiskeluoikeuksilta,
  eikä sitä enää tallenneta tai palauteta.

## 7.10.2024

- Lisätty koulutuskuntatiedot korkeakouluopiskeluoikeuksien lisätietoihin

## 8.7.2024

- Päätason suoritusten oppilaitosten nimet haetaan erikseen vahvistuspäivän mukaan

## 30.5.2024

- JOTPA-rahoitettujen opiskeluoikeuksien lisätietoihin lisätty JOTPA-asianumero kenttä.

## 16.5.2024

- Lisättu Tunti validiksi Perusopetukseen valmistavaan opetuksen kokonaislaajuuden yksiköksi.

## 22.4.2024

- Deprekoitu ESH-opiskeluoikeuden maksuttomuuteen liittyvät kentät.

## 12.3.2024

- Ammatillisen opiskeluoikeuden tutkinnon osaa pienemmistä kokonaisuuksista koostuvan suorituksen ja muun ammatillisen
  koulutuksen osasuorituksiin lisätty oma haara paikallisiin tutkinnon osiin liittyville tutkinnon osaa pienempien
  kokonaisuuksien suorituksille. Niissä tulee kirjata tutkinnon tiedot kenttään liittyyTutkintoon.

## 7.3.2024

- Opiskeluoikeutta mitätöitäessä jätetään huomiotta muut opiskeluoikeuteen samalla kertaa tehdyt muutokset. Jos
  mitätöity-tilan lisäämisen ohessa on siis esim. poistettu tai muutettu jotain suorituksia, jatkossa näitä muita muutoksia
  ei tallenneta kantaan, vaan opiskeluoikeus ainoastaan mitätöidään.
- Uutta opiskeluoikeutta ei voi enää luoda tyhjästä suoraan mitätöity-tilaisena

## 27.2.2024

- Deprekoitu predicted-arvosana -kentät:
  - IB-opiskeluoikeuden IB-tutkinnon suorituksen theoryOfKnowledge-, extendedEssay- ja creativityActionsService-kenttien arvioinneista
  - International Schoolin Diploma Core Requirements -oppiaineen suorituksesta

## 23.1.2024

- Lisätty VST-osaamismerkkien tietomalli. Osaamismerkkejä voi kuitenkin tallentaa vasta 1.8.2024 alkaen.

## 19.1.2024

- Deprekoitu tieto "erityisryhmässä" rakenteesta "erityisenTuenPäätökset"

## 21.12.2023

- Sallitaan taiteen perusopetuksen opiskeluoikeuden tilaksi väliaikaisesti keskeytynyt.

## 14.12.2023

- IB-opintoihin lisätty uusi oppiaine koodilla DIS sekä IB-tutkintoon että International Schoolille

## 28.11.2023

- Sallitaan oman äidinkielen opinnoissa myös arvosanat S ja H

## 31.10.2023

- Poistettu EB-tutkinto kokonaan European School of Helsingin opiskeluoikeudesta
- Vaihdettu EB-tutkinnon opiskeluoikeudessa suorituksen tyyppi arvoon ebtutkinto, aiemman ebtutkinto2 sijasta

## 16.10.2023

- Lisätty ESH-opiskeluoikeuden S7-vuosiluokalle mahdollisuus kirjata Preliminary-arvosanat

## 2.10.2023

- Lisätty tietomalliin mahdollisuus tallentaa EB-tutkinto omassa opiskeluoikeudessa erillään European School of Helsingin opinnoista.

## 14.09.2023

- Lisätty uuden opetussuunnitelman mukaisen lukion oppimäärän oman äidinkielen opetuksen alle siirrettävät osasuoritukset.

## 25.08.2023

- Helsingin Eurooppalaisen koulun siirtoon muutos:
  - Vuosiluokalle S5 sallitaan maksuttomuustiedon lisääminen

## 21.06.2023

- TUVA-opiskeluoikeuden siirtoon muutoksia 1.8.2023 alkaen:
  - TUVA-opiskeluoikeuden päätason suorituksen laajuuteen lasketaan jatkossa vain Hyväksytty-arvosanalla arvioidut osasuoritukset.
  - Vastaavasti osasuorituksen laajuuteen lasketaan vain Hyväksytty-arvosanalla arvioidut aliosasuoritukset.
  - TUVA-opiskeluoikeuden päätason suorituksen laajuus lasketaan automaattisesti, mutta osasuoritukselle on syötettävä jatkossa laajuus ilman hylättyjen aliosasuoritusten laajuuksia laskettuna mukaan.

## 16.05.2023

- Ylioppilastutkinnon opiskeluoikeuden lisätietojen tutkintokokonaisuuksiin lisätty kenttä aiemmin suoritetuille kokeille.

## 3.5.2023

- IB-oppiaine-osasuorituksen arvioinnin predicted- ja effort-kentät on deprekoitu.
  - Effort-arvosanaa ei jatkossa enää siirretä Koskeen.
  - Predicted gradet tallennetaan jatkossa arviointi-kentän sijaan predictedArviointi-kenttään.
- Tietomallimuutokselle ei tehdä Koskessa migraatiota, eli vanhan tietomallin mukaisesti siirretyt opiskeluoikeudet palautetaan kuten ne on aikanaan Koskeen siirretty.

## 24.4.2023

- Lukion opiskeluoikeuden LOPS 2019 mukaiseen oppiaineiden oppimäärien suoritusten osasuorituksiin lisätty
  muiden lukio-opintojen suoritukset. Mahdollistaa mm. LOPS 2019 mukaisten lukiodiplomien siirron oppiaineen oppimäärän
  suorituksille.

## 4.4.2023

- Paikallisten koulutusmoduulien tunnisteen koodisto uri -kenttä on merkitty poistettavaksi käytöstä
  eikä kentässä siirrettyjä tietoja enää tallenneta.

## 13.3.2023

- Lisätty ammattikoulujen suoritusten korotusten vaatimat tietomallimuutokset.
- Ammatillisen tutkinnon osan/osien suoritukselle lisätty kentät `korotettuOpiskeluoikeusOid`, `korotettuKeskiarvo`
  ja `korotettuKeskiarvoSisältääMukautettujaArvosanoja`.
- Ammatillisen tutkinnon osan/osien osasuorituksille ja aliosasuorituksille lisätty kenttä `korotettu`:
  - Muun tutkinnon osan suoritus
  - Muiden opintovalmiuksia tukevien opintojen suoritus
  - Yhteisen tutkinnon osan osa-alueen suoritus
- Uuden `korotettu`-kentän siirto muiden kuin ammatillisen tutkinnon osan/osien osasuorituksille ja aliosasuorituksille
  on estetty.

## 1.3.2023

- YO-tutkinnon suorituksen koulutusmoduulista on poistettu kokonaan kenttä perusteenDiaarinumero, jota ei ole koskaan käytetty

## 24.2.2023

- YTR-tietomalliin lisätty kenttiä rinnakkaisen integraation tarpeisiin

## 15.2.2023

- Taiteen perusopetuksen opiskeluoikeuteen lisätty kenttä koulutuksen toteutustapa.
- Taiteen perusopetuksen opiskeluoikeuden päätason suoritukselta poistettu arviointi-kenttä.
- Taiteen perusopetuksen osasuoritusten arvioinneista poistettu arvioijat-kenttä.

## 8.2.2023

- Ylioppilastutkinnon opiskeluoikeuteen on lisätty valinnaiset kentät sitä ennakoiden, että YO-tutkinnon opiskeluoikeudet
  tallennetaan tulevaisuudessa myös Koskeen. Datan sisällössä ainut muutos on, että YO-tutkinnon päätason suorituksen
  toimipiste-kentässä palautetaan aina jatkossa Ylioppilastutkintolautakunnan organisaation tiedot, jos muuta dataa ei ole
  saatavilla.

## 26.1.2023

- Taiteen perusopetuksen osasuorituksille lisätty valinnainen tunnustettu-rakenne.

## 19.1.2023

- Jatkuvaan oppimiseen suunnatun vapaan sivistystyön koulutuksen osasuoritusten ja aliosasuoritusten laajuus on muutettu valinnaiseksi kentäksi.

## 2.1.2023

- IB-opintoihin lisätty oppiaineet koodeilla CLA, LIT, INF, DES, SPO, MATAA ja MATAI

## 30.12.2022

- Virta-datasta luetaan opiskeluoikeuden sekä suorituksen luokittelutieto.

## 12.12.2022

- Tietomalliin lisätty taiteen perusopetuksen opiskeluoikeus.

## 30.11.2022

- Lisätty uusi muun kuin säännellyn koulutuksen tietomalli.

## 15.11.2022

- Ammatillisen perustutkinnon osatutkinnosta valmistuneilta vaaditaan keskiarvo, kun valmistumispäivä on 1.1.2022 tai sen jälkeen.

## 9.11.2022

- TUVA-koulutuksen valinnaisten opintojen kokonaislaajuus voidaan syöttää ilman osasuorituksia
- Jatkuvaan oppimiseen suunnatun vapaan sivistystyön koulutuksen opiskeluoikeuden koulutusmoduulista poistettu `kuvaus`-kenttä.
- Opiskeluoikeuden siirto lähdejärjestelmän id:llä päivittää samalla id:llä ja oppilaitos-oid:lla löytyvää opiskeluoikeutta.
  - Jos siirrossa on mukana myös opiskeluoikeuden oid, päivitetään kyseisellä oid:lla löytyvää opiskeluoikeutta.
  - Jatkossa siirrot lähdejärjestelmän id:n perusteella eivät epäonnistu, vaikka oppijalla olisi sama lähdejärjestelmän id useammalla kuin yhdellä opiskeluoikeudella, jos opiskeluoikeudet ovat eri oppilaitoksissa.
  - Jos samalla lähdejärjestelmän id:n ja oppilaitos-oid:n yhdistelmällä ei löydy opiskeluoikeutta, luodaan uusi opiskeluoikeus.

## 4.11.2022

- Suorituksen tilan deprekointi dokumentoitu selkeämmin.

## 26.10.2022

- Tietomalliin lisätty katselmoitava toteutus jatkuvaan oppimiseen suunnatulle vapaan sivistyön koulutuksen opiskeluoikeudelle. Tämän tietomallin mukaisia opiskeluoikeuksia
  ei pysty vielä tallentamaan.

## 17.10.2022

- Tietomalliin lisätty osittainen toteutus Helsingin eurooppalaista koulua varten. Tämän tietomallin mukaisia opiskeluoikeuksia
  ei pysty vielä tallentamaan.

## 4.10.2022

- Lisätty VST-KOTO-koulutuksen kieli- ja viestintäopintojen osasuorituksen alaosasuorituksen hyväksyttyihin arvosanoihin `alle_A1.1` ja `yli_C1.1`.

## 14.9.2022

- Poistettu tutkintokoulutukseen valmentavan koulutuksen perusopetuksen järjestämisluvan lisätiedoista kenttä `pidennettyOppivelvollisuus`

## 22.8.2022

- Korjattu bugi: tutkintokoulutukseen valmentavan koulutuksen tietomallissa opiskeluoikeuden tyyppi-kenttää ei ollut pakotettu arvoon "tuva"

## 17.8.2022

- Lisätty International school -opiskeluoikeuden MYP-suorituksen arviointiasteikkoon `Pass` ja `Fail` koodistosta `arviointiasteikkointernationalschool`

## 12.7.2022

- Lisätty ammatillisen koulutuksen järjestämisluvan piirissä oleville TUVA-opiskeluoikeuksille sallituksi tilaksi 'loma'

## 8.7.2022

- Lisätty TUVA-koulutuksen perusopetuksen lisätietoihin uusi kenttä `erityisenTuenPäätökset`

## 5.7.2022

- Sallitaan ammatillisen yhteisen tutkinnon osan osa-alueen uusi koodi VVAI22 (Viestintä- ja vuorovaikutus äidinkielellä)

## 4.7.2022

- Sallitaan muuttuneet ammatillisen koulutuksen yhteisten tutkinnon osien koodit:
  - 106727: Viestintä- ja vuorovaikutusosaaminen
  - 106728: Matemaattis-luonnontieteellinen osaaminen
  - 106729: Yhteiskunta- ja työelämäosaaminen

## 30.6.2022

- Vapaan sivistystyön kotoutumiskoulutuksen opetussuunnitelma 2022:
  - Poistettu kieli- ja viestintäkoulutusten arvioinnin tietomallista arvioitsijat.
  - Poistettu vaatimus arvioinnista ohjausosasuoritukselle.

## 27.6.2022

- Lisätty validaatio, että lukion 2015 oppimäärän suoritusta ei voi käyttää lukion 2019 diaarinumerojen kanssa.

## 6.6.2022

- Lisätty vapaan sivistystyön kotoutumiskoulutuksen opetussuunnitelman 2022 mukainen tietomalli

## 23.5.2022

- VST-opiskeluoikeuksiin on lisätty linkitys paikallisiin opetussuunnitelmiin ePerusteissa

## 19.5.2022

- Korjattu sallitut koodiarvot international school opiskeluoikeudelle koodistosta `arviointiasteikkoib`.
  - International school IB oppiaineen arviointi ja numeerinen international school oppiaineen arviointi.
  - Lisätty json-skeemaan hyväksytyt arvosanan koodiarvot `S` ja `F`. Poistettu json-skeemasta epävalidit koodiarvot `pass`/`fail` kyseisiltä arvioinneilta.
- TUVA-opiskeluoikeudelle lisätty uusi sallittu rahoitusmuoto työvoimakoulutus.
- TUVA-opiskeluoikeuden osasuorituksista lasketaan päätason suorituksen laajuus.
  - Osasuoritusten osasuorituksien laajuudet lasketaan vastaavasti osasuorituksen laajuudeksi.
  - Koski voi ylikirjoittaa tiedonsiirrossa annetut laajuudet.

## 22.4.2022

- TUVA-tietomallin perusopetuksen järjestämisluvan lisätiedoista poistettu tarpeettomana kenttä erityisen tuen päätöksistä.

## 5.4.2022

- Nuorten perusopetuksen oppiaineen oppimäärän suoritukseen on lisätty valinnainen kenttä "luokkaAste"

## 10.3.2022

- TUVA-tietomallin opiskeluoikeuden tilan opiskeluoikeusjaksoihin lisätty valinnainen kenttä opintojenRahoitus.
- TUVA-tietomallin osasuoritusten arviointi-kentät muutettu käyttämään uutta koodistoa arviointiasteikkotuva.
- TUVA-tietomallin perusopetuksen lisätiedoista korvattu vanhentunut ulkomailla-kenttä kentällä ulkomaanjaksot.

## 8.3.2022

- Korvattu koodiston _suorituksentyyppituva_ käyttö TUVA tietomallin osasuorituksen tyypissä koodistolla _suorituksentyyppi_.
  - Koodistokoodit siirretty uuteen koodistoon ja vanhat koodiarvot osin päivitetty.
- Poistettu nimi-kenttä TUVA-osasuoritusten koulutusmoduuleista tarpeettomana.

## 7.2.2022

- Lisätty tietomalli Tutkintokoulutukseen valmentava koulutus (TUVA)

## 13.1.2022

- Seuraavat kentät on merkätty redundanteiksi. Nämä kentät tiputetaan hiljaisesti pois siirroissa, eikä niitä sisällytetä Koskesta saataviin tietoihin:
  - Kaikkien opiskeluoikeuksien lisätiedoissa:
    - oikeusMaksuttomaanAsuntolapaikkaan
  - Aikuisten perusopetuksen opiskeluoikeuden lisätiedot:
    - tukimuodot
    - tehostetunTuenPäätös
    - tehostetunTuenPäätökset
    - vuosiluokkiinSitoutumatonOpetus
    - vammainen
    - vaikeastiVammainen
  - Esiopetuksen opiskeluoikeuden lisätiedot:
    - tukimuodot
    - Erityisen tuen päätösten alla:
      - toteutuspaikka
      - tukimuodot
  - IB-tutkinnon opiskeluoikeuden lisätiedot:
    - alle18vuotiaanAikuistenLukiokoulutuksenAloittamisenSyy
    - yksityisopiskelija
  - Lukion opiskeluoikeuden lisätiedot
    - alle18vuotiaanAikuistenLukiokoulutuksenAloittamisenSyy
    - yksityisopiskelija
  - Perusopetuksen lisäopetuksen opiskeluoikeuden lisätiedot
    - aloittanutEnnenOppivelvollisuutta
    - tukimuodot
    - tehostetunTuenPäätös
    - vuosiluokkiinSitoutumatonOpetus
    - joustavaPerusopetus
    - Erityisen tuen päätösten alla:
      - toteutuspaikka
      - tukimuodot
  - Perusopetuksen opiskeluoikeuden lisätiedot
    - tukimuodot
    - tehostetunTuenPäätös
    - Erityisen tuen päätösten alla:
      - toteutuspaikka
      - tukimuodot

## x.12.2021

- Sensitiiviseksi merkitty seuraavat:
  "alle18vuotiaanAikuistenLukiokoulutuksenAloittamisenSyy"
  "yksilöllistettyOppimäärä"
  Ammatillisen osasuorituksen lisätieto kun koodiarvona "mukautettu"
  "keskiarvoSisältääMukautettujaArvosanoja"
  "PerusopetuksenToiminta_AlueenSuoritus"

## 30.11.2021

- Lukion opiskeluoikeuteen lisätty kenttä oppimääräSuoritettu. Se täytetään automaattisesti, jos opiskeluikeudessa on
  oppimäärän vahvistettu suoritus.

## 8.9.2021

- Lukion aiemman kuin 2019 opetussuunnitelman perusteiden mukaisiin opintoihin saa siirtää maksuttomuustiedon, jos
  opiskeluoikeus on alkanut 1.1.2021 tai myöhemmin.

## 1.5.2021 - 1.8.2021

- Uuden oppivelvollisuuslain mukaisiin peruskoulun jälkeisten opintojen opiskeluoikeuksiin on lisätty mahdollisuus siirtää
  tieto koulutuksen maksuttomuudesta opiskeluoikeuden lisätiedoissa.

## 22.12.2020

- Lisätty tietomalliluonnos Vapaan sivistystyön oppivelvollisuuslinjoille. Tämä on vielä luonnos kommentointia varten ja
  tunnettuja selvityksessä olevista avoimista kysymyksistä johtuvia puutteita on vielä useita.

## 29.10.2020

- Lisätty tietomalli Pre-IB-opinnoille lukion opetussuunnitelman 2019 mukaan
- Poistettu Lukion opetussuunnitelman 2019 suorituksentyyppikoodistosta 2019 jälkiliite. Eri vuosien opetussuunnitelmat
  erotellaan vain koulutusmoduulin sisällöllä.

## 6.10.2020

- Lukion 2019 opetussuunnitelmassa suullisen kielitaidon kokeen koodisto vaihdettu kieli-koodistosta
  kielivalikoima-koodistoon
- Lukion 2019 opetussuunnitelmassa valtakunnallisia moduuleita ei voi enää lisätä temaattisiin opintoihin
- Lukion 2019 opetussuunnitelmassa valtakunnallisia moduuleita ei voi enää lisätä paikallisiin oppiaineisiin

## 24.8.2020

- poistettu toistaiseksi lukion 2019 opetussuunnitelman integraatio osana Pre IB -opintojen suorituksia.

## 13.8.2020

- Lisätty uusi Kela-rajapinta. Ei ole vielä käytössä tuotantoympäristössä.
- Lisätty ensimmäinen versio lukion 2019 opetussuunnitelman mukaisista suorituksista. Uusien suoritustyyppien tallennus
  ei ole vielä mahdollista tuotantoympäristössä.

## 17.6.2020

- Deprekoitu esiopetuksen, perusopetuksen ja perusopetuksen lisäopetuksen opiskeluoikeuden lisätiedoista kenttä "tukimuodot"
- Lisätty perusopetuksen ja perusopetuksen lisäopetuksen opiskeluoikeuden erityisen tuen ja tehostetun tuen päätöksiin (toistaiseksi deprekoinnilla piilotettu) kenttä tukimuodoista
- Lisätty esiopetuksen suoritustietoihin (toistaiseksi deprekoinnilla piilotettu) osaAikainenErityisopetus, joka käyttää koodistoa osaaikainenerityisopetuslukuvuodenaikana
- Lisätty perusopetuksen vuosiluokan suoritukseen (toistaiseksi deprekoinnilla piilotettu) kenttä osaAikainenErityisopetus
- Lisätty perusopetuksen lisäopetuksen suoritukseen (toistaiseksi deprekoinnilla piilotettu) kenttä osaAikainenErityisopetus

## 15.5.2020

- Lisätty perusopetukseen valmistavan opiskeluoikeuden tila "Loma"

## 7.4.2020

- Lisätty koulusivistyskieli-kenttä ylioppilastutkinnon, nuorten perusopetuksen oppimäärän ja lukion oppimäärän suoritukseen

## 27.3.2020

- Lisätty korkeakoulun opiskeluoikeuden lisätietoihin optionaalinen kenttä järjestäväOrganisaatio

## 26.3.2020

- Lisätty suoritustapa-rakenne nuorten perusopetuksen vuosiluokansuoritukseen

## 5.3.2020

- Lisätty kenttä oman äidinkielen opinnot suorituksiin
  - Aikuisten perusopetuksen oppimäärän suoritus
  - Aikuisten perusopetuksen alkuvaiheen suoritus
  - Lukion oppimäärän suoritus
  - Nuorten perusopetuksen vuosiluokan suoritus
  - Nuorten perusopetuksen oppimäärän suoritus
  - Perusopetukseen valmistavan opetuksen suoritus

## 14.1.2020

- Lisätty esiopetuksen opiskeluoikeuteen kenttä järjestämismuoto

## 4.12.2019

- Lisätty esiopetuksen opiskeluoikeuden lisätietoihin kentät:
  - tukimuodot
  - majoitusetu
  - kuljetusetu
  - koulukoti

## 6.11.2019

- Lisätty mahdollisuus siirtää kokonaisuuksia "Korkeakouluopintoja" ja "Yhteisten tutkinnon osien osa-alueita, lukio-opintoja tai muita jatko-opintovalmiuksia tukevia opintoja" osasuorituksina päätason suoritukselle Ammatillisen tutkinnon osa/osia.

## 19.9.2019

- Lisätty suoritustapa-kenttä nuorten perusopetuksen oppiaineen suoritukseen valmistavassa opetuksessa
- Yhteisen tutkinnon osan osa-alueita voi lisätä osasuorituksiksi suorituksiin:
  - Muun ammatillisen koulutuksen suoritus
  - Tutkinnon osaa pienemmistä kokonaisuuksista koostuva suoritus

## 4.9.2019

- Perusopetukseen valmistavan koulutuksen suoritukseen lisätty kokonaislaajuus
- Perusopetukseen valmistavan koulutuksen suorituksesta poistettu Nuorten perusopetuksen oppiaineen suoritus
- Perusopetukseen valmistavan koulutuksen suoritukseen lisätty Nuorten perusopetuksen oppiaineen suoritus valmistavassa opetuksessa

## 9.8.2019

- Lisätty kentät vammainen, vaikeastiVammainen ja sisäoppilaitosmainenMajoitus esiopetuksen lisätietoihin

## 6.6.2019

- Lisätty kenttä työssäoppimispaikanYTunnus ammatillisen koulutuksen koulutusopimukseen

## 31.5.2019

- Aikuisten perusopetuksen opiskeluoikeuden voi asettaa valmistunut tilaan, vaikka oppimäärän alkuvaiheella ei olisi vahvistusta.

## 28.4.2019

- Lisätty oppisopimuksenPurkaminen-kenttä ammatillisen oppisopimus-tietoon

## 5.4.2019

- Lisätty uskonnonOppimäärä nuorten ja aikuisten perusopetuksen sekä lukion uskonnon oppiaineeseen

## 29.3.2019

- Lisätty ulkomaanjaksot ja kotiopetusjaksot-kentät nuorten perusopetuksen lisätietoihin
- Lisätty ulkomaanjaksot-kenttä aikuiten perusopetuksen lisätietoihin

## 25.3.2019

- Lisätty ostettu-kenttä ammatillisen opiskeluoikeuteen

## 11.3.2019

- Opiskeluoikeuden päättymispäivä päätellään opiskeluoikeuden tilan opiskeluoikeusjaksoista

## 10.1.2019

- Lisätty kenttä keskiarvo ammatilliseen perustutkintoon

## 10.9.2018

- Lisätty kentät erityisenTuenPäätökset ja tehostetunTuenPäätökset nuorten perusopetuksen ja perusopetuksen lisäopetuksen lisätietoihin
- Lisätty kenttä erityisenTuenPäätökset esiopetuksen lisäopetuksen lisätietoihin
- Lisätty kenttä tehostetunTuenPäätökset aikuisten perusopetuksen lisätietoihin

## 29.8.2018

- Lisätty ammatilliseen reformin mukaiseen perustutkintoon valinnan mahdollisuus, eli kaksi uutta tutkinnon osaa:
  - Yhteisten tutkinnon osien osa-alueet, lukio-opinnot tai muita jatko-opintovalmiuksia tukevat opinnot sekä
  - Korkeakouluopinnot

## 13.8.2018

- Sallitaan perusopetuksen valmistavan opetuksen osasuorituksena nuorten perusopetuksen oppiaineen suoritus

## 12.6.2018

- Lisätty mahdollisuus suorittaa muita lukion opintoja (Esimerkiksi lukiodiplomi, taiteiden väliset opinnot, teemaopinnot) Pre IB -suorituksen osasuorituksina

## 18.5.2018

- Lisätty tunnustettu-rakenne aikuisten perusopetuksen kursseihin

## 11.4.2018

- Muutettu Valma-koulutusta niin, että yhteisen tutkinnon osan osa-alueen suoritukset voi/pitää siirtää suoraan päätason suorituksen alle

## 19.3.2018

- Sallitaan osa-aikaisuusjakson osa-aikaisuuden arvoksi 0%

## 6.3.2018

- Sallitaan saman oppiaineen suoritus useampaan kertaan perusopetuksen alkuvaiheessa

## 2.3.2018

- Lisätty validointi: ammatillisen päätason suorituksen alla ei voi käyttää useampaa kuin yhtä numeerista arviointiasteikkoa

## 1.3.2018

- Lisätty mahdollisuus syöttää yhteisen tutkinnon osan osa-alueen suorituksia Valma-kouluksen osan suoritukseen

## 21.2.2018

- Aikuisten perusopetuksen oppiaineiden ja kurssien laajuudet voi antaa kursseina

## 12.2.2018

- Näytön arvioinnin kentät arvioinnistaPäättäneet ja arviointikeskusteluunOsallistuneet muutettu valinnaisiksi

## 25.1.2018

- Lisätty aikuisten perusopetuksen oppimäärän ja alkuvaiheen suorituksiin valinnainen luokka-kenttä

## 22.1.2018

- Lisätty Perusopetuksen lisäopetuksen suoritukseen valinnainen luokka-kenttä

## 12.1.2018

- Sallitaan saman valinnaisen tutkinnonosan suoritus useampaan kertaan

## 19.12.2017

- Poistettu laajuus ammatillisen päätason suorituksen koulutussopimukset-kentästä

## 18.12.2017

- Myös valtakunnallinen lukion kurssi voi olla soveltava

## 14.12.2017

- Muutettu opiskeluoikeuksien lisätiedoista kenttä `vammainen` boolean-tyyppisestä listaksi alku-loppu päivämääräpareja

## 11.12.2017

- Muutettu ammatillisen opiskeluoikeuden lisätiedon kenttä `vaikeastiVammainen` boolean-tyyppisestä listaksi alku-loppu päivämääräpareja
- Muutettu ammatillisen opiskeluoikeuden lisätiedon kenttä `vammainenJaAvustaja` boolean-tyyppisestä listaksi alku-loppu päivämääräpareja

## 8.12.2017

- Erotettu uskonto ja elämänkatsomustieto omiksi oppiaineikseen perusopetuksessa ja lukiossa

## 4.12.2017

- Lisätty sisäoppilaitosmainen majoitus Luva-koulutuksen lisätietoihin

## 1.12.2017

- Lisätty oppimäärä (aikuisten/nuorten ops) lukioon valmistavan koulutuksen suoritukseen
- Lisätty ammatillisen opiskeluoikeuden lisätietoihin koulutusvienti

## 23.11.2017

- Poistettu rajoitus, jossa koulutussopimukset ja osaamisen hankkimistavat hyväksytään vain, jos kyseessä on reformi-suoritustapa
- Poistettu rajoitus, jossa työssäoppimisjaksot ja järjestämismuodot hyväksytään vain, jos kyseessä on ops tai näyttö-suoritustapa

## 21.11.2017

- Sallitaan saman valinnaisen oppiaineen esiintyminen useampaan kertaan perusopetuksessa

## 14.11.2017

- Ammatillisen reformin mukaiset muutokset
  - Lisätty koulutussopimukset kaikille ammatillisen päätason suorituksille
  - Lisätty osaamisenhankkimistavat ammatillisen tutkinnon-, ammatillisen tutkinnon osittaiselle- ja näyttötutkintoon valmistavan koulutuksen suorituksille
  - Lisätty erityinen tuki ja vaativan erityisen tuen erityinen tehtävä ammatillisen opiskeluoikeuden lisätiedoille
  - Ammatillisen tutkinnon ja osittaisen ammatillisen tutkinnon suorituksilla hyväksytään koulutussopimukset ja osaamisen hankkimistavat vain, jos suoritustapa on `reformi`
  - Ammatillisen tutkinnon ja osittaisen ammatillisen tutkinnon suorituksilla hyväksytään järjestämismuodot ja työssäoppimisjaksot vain, jos suoritustapa on `ops` tai `naytto`
  - Osittaisen ammatillisen tutkinnon suoritukseen on lisätty pakollinen suoritustapa tieto (`ops`, `naytto` tai `reformi`)
  - suoritustapa-koodistoon on lisätty arvo `reformi`
  - Lisätty uusi koodisto `osaamisenhankkimistapa`
  - Lisätty uusi ammatillisen arviointi-asteikon koodisto `arviointiasteikkoammatillinen15`
  - Lisätty koodistoon `ammatillisennaytonarvioinnistapaattaneet` uusi arvo `5` - `muu koulutuksen järjestäjän edustaja`

## 13.11.2017

- Muutettu vankilaopetuksessa kenttä boolean-tyyppisestä listaksi alku-loppu päivämäääräpareja

## 8.11.2017

- Poistettu ammatillisen opiskeluoikeuden lisätietojen poissaolojaksot
- Lisätty ammatillisen opiskeluoikeuden tila "Loma" yli 4 viikkoa kestävälle lomajaksolle

## 30.10.2017

- Lisätty kenttä koulukoti nuorten perusopetuksen opiskeluoikeuden lisätietohin

## 27.10.2017

- Paikallinen lukion kurssi voi olla tyyppiä "pakollinen"

## 26.10.2017

- Sallitaan kieliaineissa duplikaatit jos eri kielivalinta ja lukion matematiikassa jos eri oppimäärä

## 23.10.2017

- Poistettu arviointi näyttötutkintoon valmistavan koulutuksen osan suorituksesta
- Lisätty opiskeluvalmiuksia tukevat opinnot ammatillisen opiskeluoikeuden lisätietohin

## 18.10.2017

- Lisätty PUT/POST-rajapintojen vastausdokumenttiin opiskeluoikeuksien lähdejärjestelmäId-kenttä

## 17.10.2017

- Lisätty rahoituksenPiirissä-kenttä osaamisen tunnustamiseen
- Lisätty opintojen rahoitus myös lukion ja aikuisten perusopetuksen opiskeluoikeuksien opiskeluoikeusjaksoihin
- Muutettu pakolliseksi, seuraavien kenttien alku-tieto:
  - aikuisten perusopetuksen kentät ulkomailla, majoitusetu, oikeusMaksuttomaanAsuntolapaikkaan
  - esiopetuksen pidennettyOppivelvollisuus
  - nuorten perusopetuksen kentät pidennettyOppivelvollisuus, tehostetunTuenPäätös, joustavaPerusopetus, kotiopetus, ulkomailla, majoitusetu, kuljetusetu, oikeusMaksuttomaanAsuntolapaikkaan

## 16.10.2017

- Muutettu ammatillisen opiskeluoikeuden lisätietojen osaAikaisuus-kenttä listaksi osa-aikaisuusjaksoja (osaAikaisuusJaksot)

## 11.10.2017

- Lisätty lukion opiskeluoikeuden lisätietoihin sisäoppilaitosmainenMajoitus
- Perusopetuksen lisäopetuksen toiminta-alueen suorituksen korotus-kenttä valinnaiseksi

## 9.10.2017

Validointimuutoksia:

- Ammatillisen koulutuksen osien laajuuksien summia ei tarkisteta

## 29.9.2017

- Opiskeluoikeuden päättymispäivän sekä suorituksen vahvistuksen ja arvioinnin voi asettaa tulevaisuuteen
- Suorituksen tilaa ei enää käsitellä tietoja vastaanotettaessa, vaan tila lasketaan Koskessa arvioinnin ja vahvistuksen perusteella
- Ammatillisen tutkinnon osittaiseen suoritukseen lisätty vahvistus
- Muiden lukio-opintojen suoritukseen lisätty arviointi
- Näyttötutkintoon valmistavan koulutuksen osan suoritukseen lisätty arviointi

## 25.9.2017

- Lisätty opiskeluoikeuden tila Mitätöity

## 22.9.2017

- Poistettu yksilöllistettyOppimäärä ja painotettuOpetus perusopetuksen oppiaineen oppimäärän suorituksesta

## 20.9.2017

- Eriytetty aikuisten perusopetus omaksi opiskeluoikeustyypikseen

## 5.9.2017

- Ammatillisen tutkinnon suorituksen suoritustapa pakolliseksi

## 1.9.2017

Luetellaan muutoksia, jotka on toteutettu aiemmin, mutta joita ei ole merkitty muutoshistoriaan.

- Lisätty ammatillisen opiskeluoikeuden lisätietoja: vaikeastiVammainen, vammainenJaAvustaja, majoitus,
  sisäoppilaitosmainenMajoitus, vaativanErityisentuenYhteydessäJärjestettäväMajoitus, vankilaopetuksessa, osaAikaisuus,
  poissaolojaksot, henkilöstökoulutus
- Lisätty perusopetuksen opiskeluoikeuden lisätietoja: vaikeastiKehitysvammainen, majoitusetu, kuljetusetu,
  oikeusMaksuttomaanAsuntolapaikkaan
- Lisätty lukiokoulutuksen opiskeluoikeuden lisätietoja: oikeusMaksuttomaanAsuntolapaikkaan

## 28.8.2017

- Lisätty sisältyyOpiskeluoikeuteen-kenttä kaikkiin opiskeluoikeuksiin
- Muutettu näyttötutkintoon valmistavan koulutuksen suorituksen sekä VALMA- ja TELMA-suoritusten vahvistuksen paikkakunta valinnaiseksi

## 23.8.2017

- Poistettu opiskeluoikeuden tila Erotettu

## 10.8.2017

- Opiskeluoikeuden kenttä "id" (kokonaisluku) muutettu merkkijonotyyppiseksi kentäksi "oid"

## 8.8.2017

- Lisätty puuttuvat rakennevalidoinnit (diaarinumero) ammatillisen tutkinnon osittaiselle suoritukselle

## 7.8.2017

- Jos tutkinnon osa kuuluu päätason suorituksen tutkintoon, ei tutkinnon osan suorituksessa saa olla erillistä tutkintotietoa

## 3.8.2017

- Lisätty vammainen-kenttä perusopetuksen opiskeluoikeuden lisätietoihin

## 2.8.2017

- Lisätty perusopetuksen opiskeluoikeuden lisätietoihin kenttä `sisäoppilaitosmainenMajoitus` samoin kuin ammatillisen opiskeluoikeuden lisätiedoissa.

## 1.8.2017

- Käytetään aikuisten perusopetuksen alkuvaiheen koulutusmoduulissa suorituksentyyppi-koodiston koodia, jotta saadaan koulutusmoduulille eri koodi kuin perusopetuksen suorituksessa

## 6.7.2017

- Lisätty aikuisten perusopetuksen alkuvaiheen opinnot

## 5.7.2017

- Lisätty aikuisten perusopetuksen kurssitaso
- Hyväksytään perusopetuksen oppiaineen oppimäärän suorituksessa vain aikuisten perusopetuksen diaarinumerot (ei nuorten)

## 4.7.2017

- Erotettu aikuisten perusopetuksen oppimäärän suoritus omaksi suoritustyypikseen
- Lisätty tutkintonimikkeet ja toinenTutkintonimike-flägi osittaisen ammatillisen tutkinnon suoritukseen

## 30.6.2017

- Tutkinnonosan ryhmätieto pakolliseksi ammatillisissa perustutkinnoissa

## 29.6.2017

- Muutettu järjestämismuoto listaksi järjestämismuotojaksoja
- Muutettu perusteenDiaarinumero ja suorituskieli pakollisiksi päätason suorituksissa

## 28.6.2017

- Poistettu työssäoppimisjaksot tutkinnonosan tasolta

## 14.6.2017

- Perusopetuksen oppimäärän suoritukselta vaaditaan vähintään yksi oppiaine, jos suoritus on tilassa VALMIS
- 9.vuosiluokan suoritukseen ei voi syöttää oppiaineita, kun suoritus on VALMIS, eikä oppilas jää luokalle

## 29.5.2017

- Muutettu opiskeluoikeuden tila Katsotaan eronneeksi -> Erotettu

## 22.5.2017

- Lisätty toinenOsaamisala -flägi osittaisen ammatillisen tutkinnon suoritukseen

## 18.5.2017 (versio 2017.6.2)

- Lisätty työssäoppimisjaksot myös ammatillisiin päätason suorituksiin

## 17.5.2017

- Lisätty osaamisalat ja todistuksellaNäkyvätLisätiedot osittaisen ammatillisen tutkinnon suoritukseen

## 17.5.2017 (versio 2017.5.4)

- Lisätty tutkinnonOsanRyhmä-kenttä ammatillisen tutkinnon osan suoritukseen

## 11.5.2017

- Lisätty valinnainen kenttä työssäoppimispaikan nimi työssäoppimisjaksoihin

## 4.5.2017

- Lisätty valinnaiset alku- ja loppupäivämäärät ammatillisen opiskeluoikeuden lisätietojen hojks-osioon
- Perusopetuksen lisäopetuksessa samat opiskeluoikeuden lisätiedot kuin perusopetuksessa
- Lisätty valinnainen ryhmätieto lukion ja ammatillisen koulutuksen päätason suorituksiin

## 12.4.2017

- Lisätty perusteenDiaarinumero perusopetuksen oppiaineeseen

## 18.4.2017

- Lisätty kenttä muutSuorituskielet esiopetuksen ja perusopetuksen päätason suorituksiin

## 12.4.2017

- Lisätty perusteenDiaarinumero lukion oppiaineeseen

## 4.4.2017

- Lisätty ulkomaanjaksot LUVA-koulutuksen lisätietoihin

## 29.3.2017

- Pieniä muutoksia ja korjauksia LUVA-koulutuksen rakenteeseen

## 24.3.2017

- Lisätty LUVA-koulutukseen oppiainetaso
- Haetaan diaarinumeroita ePerusteiden lisäksi myös koodistosta koskikoulutustendiaarinumerot

## 17.3.2017

- Lisätty lukion paikalliset oppiaineet
- Lisätty kielivalinta ammatillisen tutkinnon osa osa-alueeseen (oppiaineisiin AI, TK1, VK)
- Yhteisille tutkinnon osille alisuorituksiksi osa-alueita, muille tutkinnon osille tutkinnon osaa pienempiä kokonaisuuksia
- Lisätty sanallinen arviointi lukion kursseihin
- Lisätty oman äidinkielen opinnot lukionmuutopinnot-koodistoon

## 16.3.2017

- Lisätty pakollinen-flägi ammatillisen tutkinnon osan osa-alueisiin

## 13.3.2017

- Lisätty mahdollisuus käyttää valtakunnallista koodistoa \"ammatillisenoppiaineet\" yhteisten tutkinnon osien osa-alueissa

## 10.3.2017

- Lisätty lukion "muut opinnot" eli kurssit, jotka eivät liity yksittäiseen oppiaineeseen

## 21.2.2017

- Ammatillisen tutkinnon suorituksen paikkakunta on valinnainen
- Ammatillisen tutkinnon osan suorituksen näytön kuvaus ja paikkakunta ovat valinnaisia

## 10.2.2017

Validointimuutoksia:

- Oppilaitos ei pakollinen, jos se on pääteltävissä päätason suoritusten toimipisteiden perusteella
- Osasuoritusten laajuuksien summa validoidaan pääsuorituksen laajuutta vasten vain, mikäli pääsuoritus on VALMIS
  (vaikuttaa esimerkiksi ammatillisten opintojen tutkinnon osiin ja lukion kursseihin)

## 27.1.2017

Muutoksia ammatillisen näytön tietoihin.

Lisätty:

```
näyttö.arviointi.arvioitsijat._.ntm : Boolean
näyttö.suoritusaika.alku : Date
näyttö.suoritusaika.loppu : Date
näyttö.haluaaTodistuksen : Boolean
```

Muutettu:

```
tutkintotoimikunnanNumero: String (oli Int)
arvioinnistaPäättäneet: List[Koodistokoodiviite] (oli Koodistokoodiviite)
arviointikeskusteluunOsallistuneet: List[Koodistokoodiviite] (oli Koodistokoodiviite)
```

Koodisto `ammatillisennaytonarvioinnistapaattaneet` ja `ammatillisennaytonarviointikeskusteluunosallistuneet` uudistettu.

## 26.1.2017

- Työssäoppimisjakson työtehtävät-kentän pakollisuus poistettu

## 19.1.2017

- Lisätty validaatio: opiskeluoikeuden tilahistoriassa ei saa esiintyä uusia tiloja lopullisen tilan (valmistunut, eronnut, katsotaaneronneeksi) jälkeen

## 10.1.2017

- Validointimuutos: päätason suoritus ei saa olla "kesken" jos opiskeluoikeus on "valmis"

## 21.12.2016

- Validointimuutos: VALMIS-tilassa olevilla suorituksilla oltava arviointi

## 20.12.2016

- Ammatillisten tutkinnon osien vahvistuksessa paikkakunta ei pakollinen

## 28.11.2016

- Opiskeluoikeuden ja suoritusten alkamispäivä saa olla tulevaisuudessa
- Lisätty sanallinen arviointi (kuvaus-kenttä) ammatillisten tutkinnon osien arviointiin
- Lisätty arvosana, päivä ja arvioitsijat näytön arviointiin

## 10.11.2016

- Koski ei enää hyväksy keinotekoisia henkilötunnuksia tietoja syötettäessä (loppuosan alkunumero 9)
- Suoritusten ja opiskeluoikeuksien päivämäärät eivät saa olla tulevaisuudessa (poislukien arvioity päättymispäivä)

## 9.11.2016

- Poistettu ammatillisen erityisopetuksen peruste -kenttä

## 3.11.2016

- Suoritettavien koulutusmoduulien laajuus oltava > 0

## 27.10.2016

- Poistettu opiskeluoikeudesta läsnäolotiedot (riittävä tietotaso saadaan opiskeluoikeuden tilan opiskeluoikeusjaksoista)

## 6.10.2016

- Lisätty todistuksellaNäkyvätLisätiedot Pre-IB-suoritukseen sekä perusopetuksen ja lukion oppiaineen oppimäärän suoritukseen
- Lisätty lukion kurssin suoritukseen suoritettuSuullisenaKielikokeena
- Lisätty suoritustapa, yksilöllistettyOppimäärä ja painotettuOpetus perusopetuksen oppiaineen oppimäärän suoritukseen

## 5.10.2016

- Muutettu lähdejärjestelmänId-kentän dokumentaatio: identifioidaan järjestelmän tyyppi, ei instanssia

## 3.10.2016

- Lisätty todistuksellaNäkyvätLisätiedot ammatillisen, ib-tutkinnon, lukion ja perusopetuksen todistuksia vastaaviin suorituksiin

## 30.9.2016

- Ammatillisen tutkinnon osan suorittaminen uudelleen mallinnettu: poistettu tavoite-kenttä ja lisätty mahdollisuus suorittaa osittainen tutkinto
- Poistettu tavoite-kenttä perusopetuksesta ja lukiokoulutuksesta
- Lisätty mahdollisuus suorittaa Valtakunnallinen ammatillinen tutkinnonosa Valmassa
- Lisätty mahdollisuus suorittaa Valtakunnallinen ammatillinen tutkinnonosa Telmassa
- Lisätty mahdollisuus suorittaa Valtakunnallinen ammatillinen tutkinnonosa näyttötutkintoon valmistavassa koulutuksessa

## 29.9.2016

- Luvaan lisätty suoritettuLukiodiplomina-kenttä
- Lukioon valmistavassa koulutuksessa ei ole mahdollista suorittaa lukion oppiaineen oppimäärä
- Lukioon valmistavan kurssin suorituksessa suoritettuLukiodiplomina-flägi
- Perusopetukseen valmistavaan koulutukseen lisätty perusteenDiaarinumero
- Perusopetuksesta, lisäopetuksesta ja lukiokoulutuksesta poistettu liitetiedot (lukiossa nimellä lisätiedot)
- Lisätty järjestämismuoto näyttötutkintoon valmistavan koulutuksen suoritukseen
- Lisätty alkamispäivä ja työssäoppimisjaksot näyttötutkintoon valmistavan koulutuksen osan suoritukseen
- Lisätty kuvaus näyttötutkintoon valmistavan koulutuksen osaan

## 28.9.2016

- Lisätty näytön tiedot Valman ja Telman osasuorituksiin
- Lisätty mahdollisuus syöttää muita kuin peruskoulun oppiaineen suorituksia lisäopetukseen
- Lisätty mahdollisuus syöttää lisäopetus toiminta-alueittain
- Lisätty yksilöllistettyOppimäärä perusopetuksen lisäopetuksen oppiaineen suoritukseen
- Lisätty kuvaus ulkomaanjaksoon
- Lisätty kuvaus Telma ja Valma koulutuksen osiin
- Lisätty ammatillisten tutkinnon lisätietoihin Muutos arviointiasteikossa
- Lisätty perusteenDiaarinumero Valma- ja Telma-koulutuksiin
- Lisätty työssäOppimisjaksot Valma- ja Telma-koulutuksiin
- Lisätty alkamispäivä Valma- ja Telma-koulutusten osien suorituksiin

## 27.9.2016

- Lisätty perusopetuksen valinnainen paikallinen oppiaine
- Lisätty uusi yleisivistävä arviointikoodi: valinnainen
- Lisätty perusopetuksen vuosiluokan todistuksen sekä päättötodistuksen liitteet
- Lisätty perusopetuksen oppiaineen suoritukseen tieto painotuksesta opetuksessa
- Lisätty todistuksellaNäkyvätLisätiedot perusopetuksen lisäopetukseen
- Lisätty perusopetuksen lisäopetuksen todistuksen liitetiedot
- Lisätty perusteen diaarinumero perusopetuksen lisäopetuksen suoritukseen
- Lisätty perusopetuksen lisäopetuksen opiskeluoikeuden lisätiedot (pidennetty oppivelvollisuus)
- Valmiita päätason suorituksia ei poisteta, vaikka ne puuttuisivat päivitettäessä
- Lisätty valinnainen kielikylpykieli perusopetuksen oppimäärän suoritukseen

## 26.9.2016

- Lisätty IB oppiaineen suorituksen arviointi
- Lisätty IB core aineille oma arviointiasteikko
- Lisätty IB-tutkinnon lisäpisteet

## 23.9.2016

- Lisätty IB kurssin kuvaus
- Lisätty Pre-IB oppiaineen suorituksen arviointi
- Lisätty suoritettuLukiodiplomina kenttä lukion kurssin suoritukseen
- Lisätty Luva koulutuksen suoritukseen lisätiedot ja optionaalinen diaarinumero
- Lisätty Luvan opiskeluoikeuden lisätiedot

## 21.9.2016

- Lisätty kurssinTyyppi kenttä lukion kurssin suoritukseen (pakollinen, syventävä, soveltava)

## 20.9.2016

- Oppiaineiden suorituksissa ei vaadita vahvistusta, vaikka suoritus olisi valmis
- IB-tutkintojen tiedot lisätty (työversio)
- Lukion opiskeluoikeuden lisätiedoista poistettu majoitukseen liittyvät tiedot
- Lisätty arvioituPäättymispäivä lukion ja lukioon valmistavan koulutuksen opiskeluoikeuteen
- Lisätty kuvaus-kenttä lukioon valmistaville kursseille
- Valmiita päätason suorituksia ei poisteta Koskesta, vaikka ne puuttuisivat tiedonsiirrossa opiskeluoikeuden alta
- Lukioon valmistavassa koulutuksessa on mahdollista suorittaa lukion oppiaineen oppimäärä
- Lisätty lukion oppimäärän suoritukseen lisätiedot (suullisen kielitaidon koe, lukiodiplomi, täydentävä opiskelu, muu)

## 4.7.2016

- Valma ja telma siirretty ammatillisen opiskeluoikeuden alle
- Valman ja telman osasuorituksiin voi sisällyttää lisätietoja samalla tavalla, kuin ammatillisen tutkinnon osan suoritukseen
- Valma ja telma lisätty mahdollisiksi opintojen tavoitteiksi ammatilliseen opiskeluoikeuteen

## 30.6.2016

- Erityinen koulutustehtävä valmiiksi
- Hyväksiluku lukion kurssin suoritukseen valmiiksi

## 28.6.2016

- Näyttötutkintoon valmistavassa koulutuksessa käytössä väliaikainen koodi. Tutkinto, johon koulutus tähtää on siirretty omaan tutkinto-kenttäänsä
- Näytön arvioinnissa nimenmuutos arviointiKohteet -> arviointikohteet
- Poistettu paikallinenKoodi ja kuvaus valtakunnallisilta ammatillisilta tutkinnon osilta
- Nimenmuutos ulkomaanjakso -> ulkomaanjaksot
- Perusopetus, lukio ja ammatillinen käyttävät nyt samaa koskiopiskeluoikeudentila-koodistoa opiskeluoikeuksien tiloihin
- Opiskeluoikeusjaksot pakollisia (vähintään 1). Opiskeluoikeus- ja läsnäolojaksoista poistettu redundantti loppupäivämäärä
- Tarkistetaan, että opiskeluoikeuden alkamispäivä täsmää ensimmäisen opiskeluoikeusjakson alkupäivään
- Tarkistetaan, että opiskeluoikeuden päättymispäivä täsmää opiskeluoikeuden lopettavan opiskeluoikeusjakson alkupäivään

## 27.6.2016

- Nimi muutettu ammatilliseen näyttötutkintoon valmistavan koulutuksen suorituksessa: loppumispäivä -> päättymispäivä
- Poistettu turha tunniste-taso ammatillisten tutkintojen suoritustavasta
- Lisätty erityisopetuksen peruste ammatillisen opiskeluoikeuden lisätietojen hojks-osioon
- Muutettu ammatillisen opiskeluoikeuden lisätietojen hojks:n rakennetta: poistettu hojksTehty-flagi

## 23.6.2016

- Lisätty perusopetukseen valmistava opetus
- Poistettu Suoritus.paikallinenId
- Lisätty ammatilliseen peruskoulutukseen valmentava koulutus
- Lisätty työhön ja itsenäiseen elämään valmentava koulutus

## 20.6.2016

- Lisätty lukion oppiaineen oppimäärän suoritus
- Lisätty ulkomainen vaihtoopiskelija lukion opiskeluoikeuden lisätietoihin
- Lisätty alle 18 vuotiaan aikuisten lukiokoulutuksen aloittamisen syy lukion opiskeluoikeuden lisätietoihin
- Lisätty yksityisopiskelija lukion opiskeluoikeuden lisätietoihin
- Lisätty erityinen koulutustehtävä (kesken) lukion opiskeluoikeuden lisätietoihin
- Lisätty oikeus maksuttomaan asuntolapaikkaan lukion opiskeluoikeuden lisätietoihin
- Lisätty sisäoppilaitosmainen majoitus lukion opiskeluoikeuden lisätietoihin
- Lisätty oppimäärä (aikuisten/nuorten ops) lukion oppimäärän suoritukseen
- Lisätty ulkomaanjakso lukion opiskeluoikeuden lisätietoihin
- Lisätty kuvaus paikalliseen lukiokurssiin
- Lisätty hyväksiluku lukion kurssin suoritukseen (kesken)
- Lisätty näyttötutkintoon valmistava koulutus

## 16.6.2016

- Lisätty oikeusMaksuttomaanAsuntolapaikkaan ammatilliseen koulutukseen
- Lisätty työssäoppimistiedot ammatilliseen koulutukseen

## 13.6.2016

- Lisätty mahdollisuun sanalliseen arviointiin perusopetuksessa ja perusopetuksen lisäopetuksessa
- Yhdenmukaisettu arviointi perusopetus/lisäopetus, siirretty lisäopetuksen oppiaineen suorituksen korotus-kenttä pois arvosanasta
- Perusopetuksen vuosiluokkasuoritus täydennetty

## 9.6.2016

- Lisätty "hyväksytty" kenttä kaikkiin arviointeihin. Sisään tulevassa datassa kentän arvoa ei tarvita.
- Poistettu arvioitsijat perusopetuksen ja lukion arvioinneista
- Lisätty vahvistus ja käyttäytymisenArvio perusopetuksen lukuvuosisuoritukseen
- Lisätty yksilöllistettyOppimäärä perusopetuksen oppiaineen suoritukseen
- Lisätty toiminta-alueittainen arviointi perusopetuksen oppimäärän suoritukseen
- Lisätty lisätiedot (tukimuodot, päätökset, aloittamisen lykkäys, pidennetty oppivelvollisuus, joustava perusopetus, vuosiluokkiin situotumaton opetus, ulkomaanjaksot, kotiopetus, majoitus- ja kuljetustiedot, aamu- ja iltapäivätoiminta)
- Käytetään lukion oppimäärälle uutta koulutuskoodia 309902

## 30.5.2016

- Poistettu arviointi-kenttä ammatillisista tutkinnoista
- Tehty arvioinnin päivä-kenttä pakolliseksi ammatillisen tutkinnon osissa ja lukion kursseissa

## Draft 3

- Mukana peruskoulun ja lukion päättötodistustiedot
- Epäyhteensopivuudet:

1. Opiskeluoikeudessa ja suorituksessa tyyppi-koodisto
2. Koulutusmoduulitoteutus-taso poistettu rakenteesta; suorituksen alla suoraan koulutusmoduuli
3. Vahvistuksessa pakollisina tietoina päivä, paikkakunta, myöntäjäOrganisaatio ja myöntäjäHenkilöt (vahvistus itsessään ei ole muulloin kuin VALMIS-tilaisissa suorituksissa)
4. Kaikki vapaatekstikentät, organisaatioden nimet ja koodistokoodien nimet on kielistettyjä
5. Toimipistetieto vaaditaan vain päätason suoritukselta
6. Opiskeluoikeuden suoritus-kenttä korvattu listatyyppisellä suoritukset-kentällä. Ammatillisissa opinnoissa tämä on kuitenkin aina yhden alkion lista.

## Draft 2

- Ammatillinen, tarkennettu/laajennettu
- Pieniä epäyhteensopivuuksia edelliseen

## Draft 1

- Vain ammatillinen
