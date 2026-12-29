Tee tähän tiedostoon jokin muutos, kun tiedonsiirtoprotokollan_muutoshistoria.md -testi valittaa mahdollisesta muutoksesta, mutta kyseessä on esimerkiksi refaktorointi tai muu validoinnin toimintaan vaikuttamaton muutos.

TOR-2061 - ei oikeaa muutosta
TOR-1732
TOR-2040 - validaation refaktorointi, ei toiminnallisia muutoksia
TOR-XXX - korjattu väärin deserialisoituva deprekoituva kenttä
TOR-2131 - ei muutoksia skeemaan, muutos @EnumValues-annotaation näkymiseen dokumentaatiossa.
TOR-XXX - vaihdettu dokumentaatioon termi oppilashallinto --> opintohallinto
TOR-2238 - lisätty Arvioinniton-kantaluokka, mutta itse skeeman rakenne ei ole muuttunut
TOR-2047 - Muutettu vain tietomallin käliin vaikuttavaa osaa, ei vaikutusta koulutusjärjestelmiin
TOR-2222 - lisätty tietomalliin traitteja, jolla ei ole toiminnallisia vaikutuksia
TOR-2298 - Poistettu kommentti koodista
OPHKOTO-29 - Kovakoodattu sähköposti kielitutkintojen virheiden ilmoittamiseen
OPHKOTO-28 - Bugikorjaus
OPHKOTO-17 - muutos vaikuttaa validointiin
OPHKOTO-17 - muutos vaikuttaa validointiin
OPHKOTO-57 - lisätty synteettinen kenttä, ei vaikuta tiedonsiirtoon
TOR-2704 - vain @Title-annotaation sanamuoto muuttunut, ei muutosta skeeman rakenteeseen tai tiedonsiirtoon
TOR-2708 - korjattu skeematiedostossa olevan aikajaksojen päällekkäisyysfunktion toimintaa; ei muutosta tiedonsiirtoprotokollaan
TOR-2706 - lisätty MUKS-suorituksille osasuoritusLista- ja rekursiivisetOsasuoritukset-metodien tyyppitarkennukset validointia varten; ei muutosta skeeman rakenteeseen tai tiedonsiirtoprotokollaan
TOR-2587 - lisätty Ahvenanmaan skeematiedostoon kommentti siitä, että validaatiosäännöt kirjoitetaan omikseen; ei muutosta skeeman rakenteeseen tai tiedonsiirtoprotokollaan
TOR-2706 - muutettu vain skeeman kentän kuvausta; ei muutosta skeeman rakenteeseen tai tiedonsiirtoprotokollaan.
TOR-1315 - lisätty funktio, ei muutoksia skeemaan
TOR-2759 - korjattu kovakoodattua ammatillisen yhteisten tutkinnon osien listaa, ei muutoksia skeemaan
TOR-2758 - lisätty skeemaan Virta-lähdeannotaatiot (@VirtaSource/@VirtaDerived/@VirtaNote) ja VirtaVirhe.tyyppi-kenttien @EnumValue; dokumentaatiota, ei muutosta tiedonsiirtoprotokollaan
TOR-XXX - Scala-kääntäjän ja Scalafixin tarkistusten vaatimia koodimuutoksia skeematiedostoissa; ei muutosta skeemaan
TOR-2773 - lisätty MUKS-osasuorituksen arviointi-kentälle kuvaus; ei muutosta skeeman rakenteeseen tai tiedonsiirtoprotokollaan
TOR-2760 - ammatillisen yhteisten tutkinnon osien kovakoodattu lista johdettu YhteinenTutkinnonOsa-luokan annotaatiosta; ei muutosta skeemaan
TOR-2587 - Ahvenanmaan vuosiluokan luokka opiskelijalistalle ja raportointikantaan: lisätty Opiskeluoikeus.luokka-funktioon tapaus ja vuosiluokan suoritukselle Luokallinen-trait; ei muutosta skeeman rakenteeseen tai tiedonsiirtoprotokollaan
TOR-2714 - lisätty skeemaan @HiddenFromAiemmatOpiskeluoikeudet-merkintä (vankilaopetuksessa, käyttäytymisenArvio) aiemmatOpiskeluoikeudet-massaluovutuskyselyn suodatusta ja dokumentaatiota varten; ei muutosta tiedonsiirtoprotokollaan
TOR-XXX - AmmatillisenTutkinnonOsittainenUseastaTutkinnostaSuoritus-luokan suoritustapa-kentän Scala-oletusarvossa koodiarvo ja koodistoUri olivat väärin päin; oletusarvoa ei käytetä deserialisoinnissa, ei muutosta skeemaan tai tiedonsiirtoprotokollaan
TOR-2714 - lisätty @HiddenFromAiemmatOpiskeluoikeudet-merkintä kaikille OPH:n taulukossa ei-luovutettaviksi merkityille lisätietokentille, joita Deprecated ei jo pudota (majoitus, majoitusetu, kuljetusetu, sisäoppilaitosmainenMajoitus, vaativanErityisenTuenYhteydessäJärjestettäväMajoitus, oikeusMaksuttomaanAsuntolapaikkaan, henkilöstökoulutus, jotpaAsianumero, alle18vuotiaanAikuistenLukiokoulutuksenAloittamisenSyy, yksityisopiskelija, tukimuodot, tehostetunTuenPäätös, tehostetunTuenPäätökset) kyselyn palauttamissa koulutusmuodoissa; vaikuttaa vain aiemmatOpiskeluoikeudet-kyselyn tulokseen, ei tiedonsiirtoprotokollaan
TOR-2587 - poistettu AhvenanmaanPerusopetuksenOpiskeluoikeus-luokasta validaation käyttämä kotiopetuksessa-apufunktio, joka jäi käyttämättömäksi; ei muutosta skeeman rakenteeseen tai tiedonsiirtoprotokollaan
TOR-2837 - päivitetty AhvenanmaanAmmatillinen.scala-tiedoston otsakekommentti vastaamaan Ahvenanmaan ammatillisen koulutuksen validointia; ei muutosta skeemaan tai tiedonsiirtoprotokollaan
TOR-2587 - siivottu AhvenanmaanPerusopetus.scala-tiedoston kommentit: poistettu ratkaistut avoimet kysymykset ja vanhentuneet TODO-merkinnät; ei muutosta skeemaan tai tiedonsiirtoprotokollaan
TOR-2587 - lisätty AhvenanmaanPerusopetuksenOpiskeluoikeus-kumppaniolioon traversalit, joilla Ahvenanmaan perusopetuksen arvosanat ja pakollisten oppiaineiden laajuudet piilotetaan kansalaisen näkymästä manner-Suomen tapaan; ei muutosta skeemaan tai tiedonsiirtoprotokollaan
TOR-2105 - KoodistoKoodiarvo-annotaation import päivitetty, kun Kelan koodi siirtyi luovutuspalvelu-pakettiin; ei muutosta skeemaan tai tiedonsiirtoprotokollaan
TOR-2105 - Migri ja HSL/Suomi.fi poistettu FilterNonAnnotationableSensitiveData-roolilistasta; Migrin skeema rajaa tiedot itse, ei muutosta skeemaan
TOR-2587 - päivitetty AhvenanmaanPerusopetus.scala-tiedoston otsakekommentti: vahvistuksen myöntäjäorganisaatio pidetään samana kuin manner-Suomessa; ei muutosta skeemaan tai tiedonsiirtoprotokollaan
