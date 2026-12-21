## Rajapinnat viranomaisille (luovutuspalvelu)

Tällä sivulla kuvataan rajapinnat, joilla tietyille viranomaisille voidaan luovuttaa tietoja Koskesta.

Rajapinnat ovat REST-tyyppisiä, ja dataformaattina on JSON.

Kutsut käyttävät REST-tyylistä poiketen POST-metodia, koska pyyntöjen URLit päätyvät helposti
erilaisiin lokeihin (esim. kuormantasaimet, virheilmoitukset), ja näihin lokeihin ei haluta henkilötunnuksia.

Pyynnöt luovutuspalveluun tunnistetaan TLS-kättelyn asiakasvarmenteella (mutual TLS, mTLS) ja rajataan IP-osoitteen
perusteella. Tätä varten kutsujan on ilmoitettava käytettävän varmenteen subject-tieto ja ne IP-osoitteet,
joista pyynnöt tehdään.

Salausprotokollan on oltava TLS 1.2 tai 1.3.

### Asiakasvarmenteet

Asiakasvarmenteen sekä tuotanto- että testiympäristöissä on oltava DVV:n myöntämä. Testiympäristössä hyväksytään DVV:n
testivarmenteet. Aiemmin on hyväksytty muitakin juurivarmentajia, mutta käytäntö muuttui vuoden 2026 alussa.

Tilaa DVV:ltä tuote "asiakasvarmenne" (https://dvv.fi/palveluvarmenteet). Se on tarkoitettu rajapintojen
asiakaskäyttöön, sen "extended key usage" -kentässä on "client authentication" ja varmenteen nimi on
Subject distinguished name -kentän CN-attribuutissa. Asiakasvarmenteen voimassaoloaika on enintään 12 kuukautta.

DVV:n palvelinvarmenne ei sovellu 1.10.2026 jälkeen tilattuna: siitä poistuu "client authentication"
-käyttötarkoitus ja CN-kenttä, eikä KOSKI-palvelu tue nimen lukemista Subject alternative name -kentästä.
Aiemmin tilatut palvelinvarmenteet, joissa on "client authentication", toimivat voimassaolonsa loppuun.

KOSKI-palvelussa asiakasvarmenteiden varmennus on toteutettu AWS:n työkaluilla. AWS:n asettamat tekniset
rajoitukset varmenteen avaimelle ja allekirjoitusalgoritmille löytyvät sivulta
https://docs.aws.amazon.com/elasticloadbalancing/latest/application/mutual-authentication.html , otsikon
"Requirements for certificates" alla.

KOSKI-palvelu tarvitsee varmenteesta vain subject-tiedon, mutta kätevintä voi olla toimittaa fullchain.pem-tiedosto,
mistä KOSKI-palvelun kehittäjät saavat tunnistetiedon varmasti oikeassa muodossa.

Varmenteen uusimisprosessi kannattaa rakentaa niin, että subject-nimi ei siinä muutu,
jolloin KOSKI-palvelulle ei tarvitse toimittaa uutta nimeä varmenteen uusimisen jälkeen.

Varmenteen päivittämisestä tarvitsee viestiä KOSKI-palvelulle vain siinä tapauksessa,
että varmenteen subject-kenttä muuttuu tai IP-osoitteet vaihtuvat.

Rajapintojen käyttöönoton yhteydessä on saatavissa pyynnöstä myös lista esimerkkihenkilöistä,
joiden avulla rajapintaintegraatiota on mahdollista testata.

### Varmenteisiin liittyvien virheiden käsittely

Jos varmenteella tehtävässä mutual-TLS pyynnössä on jokin tekninen virhe, esim. varmenne puuttuu, se on vanhentunut
tai välivarmenteet puuttuvat pyynnöstä, luovutuspalvelun toteutus katkaisee TCP-yhteyden kokonaan
TLS-kättelyn aikana. Näissä tilanteissa luovutuspalvelu ei siis palauta mitään selväkielistä virheilmoitusta.

Mikäli pyyntö on teknisesti kunnossa, mutta esim. käyttöoikeuksissa, IP-osoitteiden rekisteröinnissä,
tai muussa vastaavassa konfiguraatiossa on ongelmia, palautetaan http-virhekoodi ja tilanteesta riippuen mahdollisesti
lisätietoja vastauksen body:ssä.

------------

## /koski/api/luovutuspalvelu/valvira/

Tällä kutsulla Lupa- ja valvontavirasto (LVV, entinen Valvira) voi hakea suoritustietoja.

Esimerkkipyyntö

    GET /koski/api/luovutuspalvelu/valvira/010326-953H HTTP/1.1

Esimerkkivastaus

    HTTP/1.1 200 OK
    Content-Type: application/json

    {
      "henkilö": {
        "hetu": "010326-953H"
      },
      "opiskeluoikeudet": [
        {
          ...
          "suoritukset": [
            {
              "koulutusmoduuli": {
                "tunniste": {
                  "koodiarvo": "371101",
                  "nimi": {
                    "fi": "Sosiaali- ja terveysalan perustutkinto",
                    ...
                  },
                  ...
                },
                ...
              },
              ...
            }
          ],
          ...
        }
      ]
    }

Palautettavan JSON-rakenteen tietomallin dokumentaatio on
<a href="/koski/json-schema-viewer/?schema=valvira-oppija-schema.json">täällä</a>.

Rajapinta palauttaa tiedot vain, jos oppijalla on LVV:tä kiinnostavien ammattitutkintojen suorituksia.
Tällä hetkellä niitä ovat sosiaali- ja terveysalan perustutkinto (371101), hieroja (371171) ja
hieronnan ammattitutkinto (374111).

Mikäli oppijaa tai suorituksia ei löydy, palauttaa rajapinta

    HTTP/1.1 404 Not Found
    Content-Type: application/json

    ...

## /koski/api/luovutuspalvelu/suomifi/rekisteritiedot

Tällä kutsulla DVV:n Suomi.fi-palvelu hakee henkilön opiskeluoikeustiedot henkilötunnuksen perusteella.
Rajapinta korvaa aiemman palveluväylän (X-Road) kautta toimineen SOAP-rajapinnan JSON-pohjaisella toteutuksella.

Rajapinta palauttaa oppilaitokset ja niiden opiskeluoikeudet tiivistettynä: opiskeluoikeuden tila,
alkamis- ja päättymispäivä sekä suorituksen nimi.

Rajapinta ei palauta muun kuin säännellyn koulutuksen, taiteen perusopetuksen, kielitutkintojen eikä
Ahvenanmaan perusopetuksen opiskeluoikeuksia eikä vapaan sivistystyön vapaatavoitteisen koulutuksen tai osaamismerkkien
suorituksia.

### Esimerkkipyyntö

    POST /koski/api/luovutuspalvelu/suomifi/rekisteritiedot HTTP/1.1
    Content-Type: application/json

    {
      "hetu": "180859-914S"
    }

### Esimerkkivastaus

    HTTP/1.1 200 OK
    Content-Type: application/json

    {
      "oppilaitokset": [
        {
          "nimi": {
            "fi": "Stadin ammatti- ja aikuisopisto",
            "sv": "Stadin ammatti- ja aikuisopisto",
            "en": "Stadin ammatti- ja aikuisopisto"
          },
          "opiskeluoikeudet": [
            {
              "tila": {
                "fi": "Valmistunut",
                "sv": "Utexaminerad",
                "en": "Graduated"
              },
              "alku": "2012-09-01",
              "loppu": "2016-05-31",
              "nimi": {
                "fi": "Luonto- ja ympäristöalan perustutkinto",
                "sv": "Grundexamen i natur och miljö"
              }
            }
          ]
        }
      ]
    }

Mikäli oppijaa ei löydy, palauttaa rajapinta tyhjän listan oppilaitoksia:

    HTTP/1.1 200 OK
    Content-Type: application/json

    {
      "oppilaitokset": []
    }

## /koski/api/luovutuspalvelu/kela/hetu

Esimerkkipyyntö

    POST /koski/api/luovutuspalvelu/kela/hetu HTTP/1.1
    Content-Type: application/json

    {
      "hetu": "180859-914S"
    }
Esimerkkivastaus

    HTTP/1.1 200 OK
    Content-Type: application/json

    {
      "henkilö": {
        "oid": "1.2.246.562.24.123456789",
        "hetu": "180859-914S",
        "syntymäaika": "1959-08-18",
        "etunimi": "Matti",
        "sukunimi": "Mallikas",
        "kutsumanimi": "Matti"
      },
      "opiskeluoikeudet": [
        {
          "oid": "1.2.246.562.15.31643973527",
          "versionumero": 1,
          "aikaleima": "2018-09-25T14:03:58.700770",
          ...
        },
        ...
      ]
    }

Palautettavan JSON-rakenteen tietomallin dokumentaatio on
<a href="/koski/json-schema-viewer/?schema=kela-oppija-schema.json">täällä</a>.

## /koski/api/luovutuspalvelu/kela/hetut

Tällä kutsulla haetaan usean (max. 1000 kpl) henkilön tiedot henkilötunnusten perusteella.

Tällä kutsulla ei voi hakea `ylioppilastutkinto`-tyyppisiä opiskeluoikeuksia,
koska ne vaatisivat erilliset taustajärjestelmäkutsut (Ylioppilastutkintorekisteri) jokaiselle
henkilötunnukselle.

Esimerkkipyyntö

    POST /koski/api/luovutuspalvelu/kela/hetut HTTP/1.1
    Content-Type: application/json

    {
      "hetut": ["180859-914S", "020654-9025", "010326-953H"]
    }

Esimerkkivastaus

    HTTP/1.1 200 OK
    Content-Type: application/json

    [
      {
        "henkilö": {
          "oid": "1.2.246.562.24.123456789",
          "hetu": "180859-914S",
          "syntymäaika": "1959-08-18",
          "etunimi": "Matti",
          "sukunimi": "Mallikas",
          "kutsumanimi": "Matti"
        },
        "opiskeluoikeudet": [
          {
            "oid": "1.2.246.562.15.31643973527",
            "versionumero": 1,
            "aikaleima": "2018-09-25T14:03:58.700770",
            ...
          },
          ...
        ]
      },
      ...
    ]

Palautettavan JSON-rakenteen tietomallin dokumentaatio on
<a href="/koski/json-schema-viewer/?schema=kela-oppija-schema.json">täällä</a>.

## /koski/api/luovutuspalvelu/kela/versiohistoria/:opiskeluoikeusOid

Tällä kutsulla haetaan taulukkomuodossa tiedot yhden opiskeluoikeuden historian versionumeroista ja aikaleimoista.

Esimerkkipyyntö

    GET /koski/api/luovutuspalvelu/kela/versiohistoria/1.2.246.562.15.67702618348 HTTP/1.1

Esimerkkivastaus

    [
      {
        "opiskeluoikeusOid": "1.2.246.562.15.67702618348",
        "versionumero": 1,
        "aikaleima": "2023-10-07T16:55:53.909669"
      },
      {
        "opiskeluoikeusOid": "1.2.246.562.15.67702618348",
        "versionumero": 2,
        "aikaleima": "2023-11-01T16:57:03.182493"
      },
      {
        "opiskeluoikeusOid": "1.2.246.562.15.67702618348",
        "versionumero": 3,
        "aikaleima": "2023-11-08T08:08:54.436018"
      }
    ]

## /koski/api/luovutuspalvelu/kela/versiohistoria/:opiskeluoikeusOid/:versionumero

Esimerkkipyyntö

    GET /koski/api/luovutuspalvelu/kela/versiohistoria/1.2.246.562.15.67702618348/2 HTTP/1.1

Tällä kutsulla haetaan yhden opiskeluoikeuden tiedot versiohistoriasta. Palautettavan datan rakenne on sama kuin päärajapinnassa
/koski/api/luovutuspalvelu/kela/hetu . Eli oppijan tiedot palautetaan, ja opiskeluoikeus palautetaan taulukossa, jossa on ainoastaan
pyydetty opiskeluoikeus.

Esimerkkivastaus

    {
      "henkilö": {
        "oid": "1.2.246.562.24.00000000007",
        "hetu": "220109-784L",
        "etunimet": "Kaisa",
        "sukunimi": "Koululainen",
        "kutsumanimi": "Kaisa"
      },
      "opiskeluoikeudet": [
        {
          "oid": "1.2.246.562.15.67702618348",
          "versionumero": 2,
          "aikaleima": "2023-11-01T16:57:03.182493",
          ...
        }
      ]
    }

Palautettavan JSON-rakenteen tietomallin dokumentaatio on
<a href="/koski/json-schema-viewer/?schema=kela-oppija-schema.json">täällä</a>.

## /koski/valpas/api/luovutuspalvelu/kela/hetu

Esimerkkipyyntö

    POST /koski/valpas/api/luovutuspalvelu/kela/hetu HTTP/1.1
    Content-Type: application/json

    {
      "hetu": "180859-914S"
    }

Esimerkkivastaus

    HTTP/1.1 200 OK
    Content-Type: application/json

    {
      "henkilö": {
        "oid": "1.2.246.562.24.123456789",
        "hetu": "181005A1560",
        ...
      },
      "oppivelvollisuudenKeskeytykset": [
        {
          "uuid": "0b457498-7392-48aa-821e-45234f853588",
          ...
        },
        {
          "uuid": "4f7c49b7-8f29-4b0a-85cf-9d2318c205b8",
          ...
        }
      ]
    }

Palautettavan JSON-rakenteen tietomallin dokumentaatio on
<a href="/koski/json-schema-viewer/?schema=valpas-kela-oppija-schema.json">täällä</a>.

## /koski/valpas/api/luovutuspalvelu/kela/hetut

Esimerkkipyyntö

    POST /koski/valpas/api/luovutuspalvelu/kela/hetut HTTP/1.1
    Content-Type: application/json

    {
      "hetut": ["181005A1560", "...", "..."]
    }

Esimerkkivastaus

    HTTP/1.1 200 OK
    Content-Type: application/json

    [
      {
        "henkilö": {
          "oid": "1.2.246.562.24.123456789",
           "hetu": "181005A1560",
          ...
        },
        "oppivelvollisuudenKeskeytykset": [
          {
            "uuid": "0b457498-7392-48aa-821e-45234f853588",
            ...
          },
          {
            "uuid": "4f7c49b7-8f29-4b0a-85cf-9d2318c205b8",
            ...
          }
        ]
      },
      ...
    ]

Palautettavan JSON-rakenteen tietomallin dokumentaatio on
<a href="/koski/json-schema-viewer/?schema=valpas-kela-oppija-schema.json">täällä</a>.

## /koski/api/luovutuspalvelu/migri/hetu
## /koski/api/luovutuspalvelu/migri/oid

Näillä kutsuilla haetaan henkilön oppija-data hetun tai oppija-oidin perusteella.

Käytössä olevat parametrit (oletusarvo suluissa):

- `ykitiedot` (false): palautetaanko henkilön yleisen kielitutkinnon (YKI) tiedot Koski-tietojen sijaan. Tällöin
  YKI-tiedot palautetaan kentässä `ykitiedot` ja `opiskeluoikeudet`-lista on tyhjä. Ilman parametria `ykitiedot`-kenttää
  ei palauteta, eikä YKI-tietoja sisällytetä opiskeluoikeuksiin. Jos henkilöllä ei ole YKI-tietoja, kutsu palauttaa
  virheen 404. Parametri ei ole vielä käytössä tuotantoympäristössä: siellä se jätetään huomiotta.

Palautettavan JSON-rakenteen tietomallin dokumentaatio on <a href="/koski/json-schema-viewer/?schema=migri-oppija-schema.json">täällä</a>.

### Esimerkkipyynnöt

    POST /koski/api/luovutuspalvelu/migri/hetu HTTP/1.1
    Content-Type: application/json
    Body: {
      "hetu": "180859-914S"
    }

    POST /koski/api/luovutuspalvelu/migri/oid HTTP/1.1
    Content-Type: application/json
    Body: {
      "oid": "1.2.246.562.24.82405337123"
    }

    POST /koski/api/luovutuspalvelu/migri/oid?ykitiedot=true HTTP/1.1
    Content-Type: application/json
    Body: {
      "oid": "1.2.246.562.24.82405337123"
    }

### Esimerkkivastaus, kun ykitiedot=true

    {
        "henkilö": ...,
        "opiskeluoikeudet": [],
        "ykitiedot": [...]
    }

## /koski/api/luovutuspalvelu/migri/valinta/hetut
## /koski/api/luovutuspalvelu/migri/valinta/oid

Näillä kutsuilla haetaan usean henkilön (enintään 5000 kpl) valintakoetulokset henkilötunnusten tai oppija-oidien perusteella.

### Esimerkkipyynnöt

    POST /koski/api/luovutuspalvelu/migri/valinta/hetut HTTP/1.1
    Content-Type: application/json
    Body: {
      "hetut": ["180859-914S", "020654-9025", "010326-953H"]
    }

    POST /koski/api/luovutuspalvelu/migri/valinta/oid HTTP/1.1
    Content-Type: application/json
    Body: {
        "oids": ["1.2.246.562.24.82405337123", "1.2.246.562.24.82405337995"]
    }

Tiedot haetaan Valintarekisteristä. Koski välittää pyynnöt Valintarekisterin rajapintaan ja palauttaa vastaukset kutsujalle.

Katso esimerkkivastaukset ja virhekoodit tarkemmin [Valintarekisterin dokumentaatiosta](https://wiki.eduuni.fi/spaces/ophPPK/pages/262277164/Valintarekisterin+rajapinta+Migrille).

## /koski/api/luovutuspalvelu/ytl/oppijat

Tällä kutsulla haetaan usean (enintään 1000 kpl) henkilön tiedot henkilötunnusten tai
oppija-oidien perusteella.

### Esimerkkipyyntö

    POST /koski/api/luovutuspalvelu/ytl/oppijat HTTP/1.1
    Content-Type: application/json

    {
      "hetut": ["180859-914S", "020654-9025", "010326-953H"],
      "oidit": ["1.2.246.562.24.82405337123", "1.2.246.562.24.82405337995"],
      "opiskeluoikeuksiaMuuttunutJälkeen": "2022-01-27T05:27:49.276Z"
    }

### Ammatillisten erityisoppilaitosten käsittely

Mikäli opiskeluoikeuden tiedoissa esiintyy missä tahansa (oppilaitos, organisaatiohistoria, suoritus, vahvistus)
ammatillinen erityisoppilaitos, ei oppijan tiedoissa palauteta mitään organisaatiotietoja.

### Linkitettyjen oppijoiden käsittely

Jos oppijaan on linkitetty toisia oppijoita, palautetaan aina kaikki saman henkilön opiskeluoikeudet riippumatta
siitä, millä oppija-oidilla ne on tallennettu. Jos samaa oppijaa kysytään useammalla eri oidilla tai hetulla,
palautetaan sama lista opiskeluoikeuksia niille kaikille.

### opiskeluoikeuksiaMuuttunutJälkeen

opiskeluoikeuksiaMuuttunutJälkeen on valinnainen parametri. Jos se on määritelty, palautetaan oppijan opiskeluoikeudet
vain, jos jokin hänen opiskeluoikeutensa on muuttunut kyseisen ajanhetken jälkeen. Aikaleima on määriteltävä
esimerkkipyynnön mukaisesti UTC-ajassa. Huomioitavia erikoistapauksia:

1. Jos oppijan opiskeluoikeuksia on mitätöity ajanhetken jälkeen, palautetaan oppijan tiedot tyhjällä opiskeluoikeudet-listalla,
vaikka normaalitapauksissa oppijaa ei palauteta lainkaan, jos hänellä ei ole yhtään YTL:ää kiinnostavaa opiskeluoikeutta.
2. Jos oppijaan on linkitetty muita oppijoita, palautetaan oppijan opiskeluoikeudet aina. Tämä johtuu siitä, että
järjestelmässä ei ole saatavilla tietoa linkityksen tapahtumisajasta, joten sen oletetaan varmuuden vuoksi aina
tapahtuneen annetun ajanhetken jälkeen.

### Esimerkkivastaus

    HTTP/1.1 200 OK
    Content-Type: application/json

    [
      {
        "henkilö": {
          ...
        },
        "opiskeluoikeudet": [
          {
            ...
          },
          ...
        ]
      },
      ...
    ]

Palautettavan JSON-rakenteen tietomallin dokumentaatio on
<a href="/koski/json-schema-viewer/?schema=ytl-oppija-schema.json">täällä</a>.

## /koski/valpas/api/luovutuspalvelu/ytl/oppijat

Tällä kutsulla haetaan usean (enintään 1000 kpl) henkilön tiedot henkilötunnusten tai
oppija-oidien perusteella.

### Esimerkkipyyntö

    POST /koski/valpas/api/luovutuspalvelu/ytl/oppijat HTTP/1.1
    Content-Type: application/json

    {
      "hetut": ["180859-914S", "020654-9025", "010326-953H"],
      "oidit": ["1.2.246.562.24.82405337123", "1.2.246.562.24.82405337995"]
    }

### Esimerkkivastaus

    HTTP/1.1 200 OK
    Content-Type: application/json

    [
      {
        "oppijaOid": "1.2.246.562.24.00000000001",
        ...
      },
      ...
    ]

Palautettavan JSON-rakenteen tietomallin dokumentaatio on
<a href="/koski/json-schema-viewer/?schema=ytl-valpas-oppija-schema.json">täällä</a>.

Jos rajapinta ei palauta vastaavan oppijan tietoja, oppijan tietoja ei löydy Valppaasta, eikä oikeutta koulutuksen maksuttomuuteen voida
sen myötä päätellä Valppaan tietojen perusteella.

Hetu palautetaan vain oppijoille, jotka on haettu hetun avulla.


## /koski/api/luovutuspalvelu/keha/sdg/hetu

Tällä kutsulla haetaan yhden henkilön tiedot henkilötunnuksen perusteella.

Käytössä olevat parametrit (oletusarvo suluissa):

- `osasuoritukset` (false): palautetaanko suoritusten osasuoritukset
- `vainVahvistetut` (false): palautetaanko vain vahvistetut suoritukset
- `valintatiedot` (false): palautetaanko henkilön opiskelijavalintatiedot eli hakemukset ja hakutoiveet sekä
  valinnan, opiskelupaikan vastaanoton ja ilmoittautumisen tilat. Hakutoiveen mukana palautetaan myös hakukohteen
  koulutuksen NQF- ja EQF-tasot sekä opintojen laajuus. Tiedot haetaan Opintopolun
  opiskelijavalintapalveluista. Jos valintatietoja ei saada haettua, koko kutsu palauttaa virheen 503.
  Parametri ei ole vielä käytössä tuotantoympäristössä: siellä se jätetään huomiotta.

### Esimerkkipyyntö

    POST /koski/api/luovutuspalvelu/keha/sdg/hetu?vainVahvistetut=false&osasuoritukset=false&valintatiedot=true HTTP/1.1
    Content-Type: application/json

    {
      "hetu": "180859-914S"
    }

### Esimerkkivastaus

    HTTP/1.1 200 OK
    Content-Type: application/json

    {
        "henkilö": ...,
        "opiskeluoikeudet": [...],
        "valintatiedot": {
            "hakemukset": [...]
        }
    }

Kenttä `valintatiedot` palautetaan vain, kun parametri `valintatiedot=true` on annettu. Tällöin myös henkilö, jolla
ei ole lainkaan opiskeluoikeuksia KOSKI-tietovarannossa, palautetaan kenttien `henkilö` ja `valintatiedot` sekä
tyhjän `opiskeluoikeudet`-listan kanssa; ilman parametria tällaisen henkilön haku palauttaa virheen 404.

Palautettavan JSON-rakenteen tietomallin dokumentaatio on
<a href="/koski/json-schema-viewer/?schema=sdg-oppija-schema.json">täällä</a>.
