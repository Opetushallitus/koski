import { Page } from '@playwright/test'
import { expect, test } from './base'
import { virkailija } from './setup/auth'
import {
  LukioKatselu,
  UusiLukioKatselu,
  VanhaLukioKatselu
} from './pages/oppija/components/LukioKatselu'

const VARIANTIT: Array<{
  nimi: string
  luoKatselu: (page: Page, otsikko: string | RegExp) => LukioKatselu
}> = [
  {
    nimi: 'vanha',
    luoKatselu: (page, otsikko) => new VanhaLukioKatselu(page, otsikko)
  },
  {
    nimi: 'uusi',
    luoKatselu: (page) => new UusiLukioKatselu(page)
  }
]

for (const variantti of VARIANTIT) {
  test.describe(`Lukiokoulutus 2019: ${variantti.nimi} käyttöliittymä`, () => {
    test.use({ storageState: virkailija('pää') })

    test.beforeEach(async ({ fixtures }) => {
      await fixtures.reset()
    })

    test.describe('Lukion päättötodistus', () => {
      // Uusilukio, Ulla (250605A518Y)
      const oid = '1.2.246.562.24.00000000015'
      let katselu: LukioKatselu

      test.beforeEach(async ({ page }) => {
        katselu = variantti.luoKatselu(page, 'Lukion oppimäärä')
        await katselu.goto(oid)
      })

      test('Tutkinto ja oppilaitos näytetään oppijan suorituksissa', async () => {
        await expect(katselu.koulutusNimi).toHaveText('Lukion oppimäärä')
        await expect(katselu.koulutusKoodi).toHaveText('309902')
        await expect(katselu.toimipiste).toHaveText('Jyväskylän normaalikoulu')
      })

      test('Opiskeluoikeuden tiedot näytetään', async () => {
        await expect(katselu.opiskeluoikeudenTiedot).toContainText(
          'Opiskeluoikeuden voimassaoloaika: 1.8.2019 — 5.9.2021'
        )

        await katselu.odotaTilaHistoria([
          { päivä: '5.9.2021', tila: 'Valmistunut' },
          { päivä: '1.8.2019', tila: 'Läsnä' }
        ])

        await expect(katselu.oppimääräSuoritettu).toHaveText('kyllä')
      })

      test('Suorituksen tiedot näytetään', async () => {
        await expect(katselu.oppimäärä).toHaveText(
          'Lukio suoritetaan nuorten opetussuunnitelman mukaan'
        )
        await expect(katselu.suorituskieli).toHaveText('suomi')
        await expect(katselu.ryhmä).toHaveText('AH')
        await expect(katselu.koulusivistyskieli).toHaveText('suomi')

        const taydentavat = katselu.omanÄidinkielenOpinnot()
        await expect(taydentavat.arvosana).toHaveText('8')
        await expect(taydentavat.arviointipäivä).toHaveText('4.9.2021')
        await expect(taydentavat.kieli).toHaveText('saame, lappi')
        await expect(taydentavat.laajuus).toHaveText('3 op')

        const vahvistus = katselu.vahvistus()
        await expect(vahvistus.tila).toHaveText('Suoritus valmis')
        await expect(vahvistus.päivä).toContainText('15.5.2020')
        await expect(vahvistus.paikka).toContainText('Jyväskylä')
        await expect(vahvistus.henkilöTeksti).toContainText('Reijo Reksi')
        await expect(vahvistus.henkilöTeksti).toContainText('rehtori')
      })

      test('Puhvi-koe, suullisen kielitaidon kokeet ja lukiodiplomit näytetään', async () => {
        const puhviKoe = katselu.puhviKoe()
        await expect(puhviKoe.arvosana).toHaveText('7')
        await expect(puhviKoe.kuvaus).toContainText('Puhvikokeen kuvaus')
        await expect(puhviKoe.päivä).toContainText('30.8.2019')

        const kokeet = katselu.suullisenKielitaidonKokeet()
        await expect(kokeet).toHaveCount(2)

        const englanti = katselu.suullisenKielitaidonKoe(
          kokeet.filter({ hasText: 'englanti' })
        )
        await expect(englanti.kieli).toHaveText('englanti')
        await expect(englanti.arvosana).toHaveText('6')
        await expect(englanti.taitotaso).toHaveText('B1.1')
        await expect(englanti.kuvaus).toContainText(
          'Englannin suullisen kielitaidon koe'
        )
        await expect(englanti.päivä).toContainText('3.9.2019')

        const espanja = katselu.suullisenKielitaidonKoe(
          kokeet.filter({ hasText: 'espanja' })
        )
        await expect(espanja.kieli).toHaveText('espanja')
        await expect(espanja.arvosana).toHaveText('S')
        await expect(espanja.taitotaso).toHaveText('Yli C1.1')
        await expect(espanja.kuvaus).toContainText('Puhetaito äidinkielen tasolla')
        await expect(espanja.päivä).toContainText('3.9.2019')

        const diplomit = katselu.lukiodiplomit()
        await expect(diplomit).toHaveCount(1)
        const liikunta = katselu.lukiodiplomi(diplomit.nth(0))
        await expect(liikunta.tunniste).toContainText('Liikunnan lukiodiplomi')
        await expect(liikunta.arvosana).toHaveText('6')
        await expect(liikunta.päivä).toContainText('15.8.2025')
      })

      test('Oppiaineiden ja kurssien arvosanat näytetään', async () => {
        const ai = katselu.oppiaineRivi('AI')

        await expect(
          katselu.kurssinArvosana(katselu.kurssi(ai, 'ÄI1'))
        ).toHaveText('8')
        await expect(
          katselu.kurssinArvosana(katselu.kurssi(ai, 'ÄI2'))
        ).toHaveText('8')
        await expect(
          katselu.kurssinArvosana(katselu.kurssi(ai, 'ÄI3'))
        ).toHaveText('8')

        await expect(katselu.oppiaineenLaajuusArvioitu(ai)).toHaveText('6')
        await expect(
          katselu.oppiaineenLaajuusHyväksytystiArvioitu(ai)
        ).toHaveText('6')
        await expect(katselu.oppiaineenArvosana(ai)).toHaveText('9')
        await expect(katselu.oppiaineenTilaTitle(ai)).toHaveAttribute(
          'title',
          'Suoritus valmis'
        )
      })
    })

    test.describe('Lukion oppiaineiden oppimäärien suoritus', () => {
      test.describe('Laajuuksien erottelu', () => {
        // Vajaa-Suoritus, Lukiolainen (010105A1995)
        const oid = '1.2.246.562.24.00000000161'
        let katselu: LukioKatselu

        test.beforeEach(async ({ page }) => {
          katselu = variantti.luoKatselu(page, 'lukion aineopinnot')
          await katselu.goto(oid)
        })

        test('Arvioitu ja hyväksytysti arvioitu laajuus näytetään erikseen oppiaineelle', async () => {
          await expect(katselu.oppiaineetOtsikkoArvioitu).toHaveText(
            'Arvioitu (opintopistettä)'
          )
          await expect(
            katselu.oppiaineetOtsikkoHyväksytystiArvioitu
          ).toHaveText('Hyväksytysti arvioitu (opintopistettä)')

          const fy = katselu.oppiaineRivi('FY')
          await expect(katselu.oppiaineenLaajuusArvioitu(fy)).toHaveText('6')
          await expect(
            katselu.oppiaineenLaajuusHyväksytystiArvioitu(fy)
          ).toHaveText('4')
        })
      })

      test.describe('Perustiedot', () => {
        // Uusilukionaineopiskelija, Urho (010705A6119)
        const oid = '1.2.246.562.24.00000000016'
        let katselu: LukioKatselu

        test.beforeEach(async ({ page }) => {
          katselu = variantti.luoKatselu(page, 'lukion aineopinnot')
          await katselu.goto(oid)
        })

        test('Tutkinto ja oppilaitos näytetään, suoritustyyppi näkyy otsikossa', async () => {
          await expect(katselu.koulutusNimi).toHaveText('Lukion aineopinnot')
          await expect(katselu.toimipiste).toHaveText('Jyväskylän normaalikoulu')
          await expect(katselu.suoritustyyppiOtsikko).toHaveText(
            'Lukion aineopinnot'
          )
        })

        test('Opiskeluoikeuden tiedot näytetään', async () => {
          // Toisin kuin "Lukion oppimäärä" -suoritustyypillä, tällä ei ole
          // oppimääräSuoritettu-kenttää lainkaan.
          await expect(katselu.oppimääräSuoritettu).toHaveCount(0)

          await katselu.odotaTilaHistoria([
            { päivä: '5.9.2021', tila: 'Valmistunut' },
            { päivä: '1.8.2019', tila: 'Läsnä' }
          ])
        })

        test('Oppimäärä-only-kentät eivät näy aineopinnoilla', async () => {
          // "Lukion oppimäärä" -suoritustyypille ominaiset kentät/rivit eivät
          // kuulu "Lukion aineopinnot" -suoritukseen skeemassa (koulusivistys-
          // kieli, oman äidinkielen opinnot) tai niitä ei vaadita/tallenneta
          // sille (vahvistus - backend tyhjentää sen jokaisella tallennuksella,
          // ks. KoskiValidator.clearVahvistukset).
          await expect(katselu.koulusivistyskieli).toHaveCount(0)
          await expect(katselu.omanÄidinkielenOpinnot().arvosana).toHaveCount(
            0
          )
          await expect(katselu.vahvistus().tila).toHaveCount(0)
        })

        test('Suullisen kielitaidon koe näytetään', async () => {
          const kokeet = katselu.suullisenKielitaidonKokeet()
          await expect(kokeet).toHaveCount(1)

          const espanja = katselu.suullisenKielitaidonKoe(kokeet.nth(0))
          await expect(espanja.kieli).toHaveText('espanja')
          await expect(espanja.arvosana).toHaveText('S')
          await expect(espanja.taitotaso).toHaveText('Yli C1.1')
          await expect(espanja.kuvaus).toContainText(
            'Puhetaito äidinkielen tasolla'
          )
          await expect(espanja.päivä).toContainText('3.9.2019')
        })
      })
    })
  })
}

const SAAVUTETTAVUUS_OIDIT: Array<{ nimi: string; oid: string }> = [
  // Uusilukio, Ulla (250605A518Y) - "Lukion oppimäärä"
  { nimi: 'oppimäärä', oid: '1.2.246.562.24.00000000015' },
  // Uusilukionaineopiskelija, Urho (010705A6119) - "Lukion aineopinnot",
  // rakenteellisesti erilainen (ei vahvistus-lohkoa, vähemmän rivejä).
  { nimi: 'aineopinnot', oid: '1.2.246.562.24.00000000016' }
]

for (const { nimi, oid } of SAAVUTETTAVUUS_OIDIT) {
  test.describe(`Lukiokoulutus 2019: saavutettavuus, uusi käyttöliittymä, ${nimi}`, () => {
    test.use({ storageState: virkailija('pää') })

    test.beforeEach(async ({ fixtures }) => {
      await fixtures.reset()
    })

    test('Sivulla ei saavutettavuusvirheitä, katselutila', async ({
      page,
      makeAxeBuilder
    }) => {
      const katselu = new UusiLukioKatselu(page)
      await katselu.goto(oid)

      const accessibilityScanResults = await makeAxeBuilder()
        .exclude('.oppija-haku')
        .analyze()
      expect(accessibilityScanResults.violations).toEqual([])
    })

    test('Sivulla ei saavutettavuusvirheitä, muokkaustila', async ({
      page,
      makeAxeBuilder
    }) => {
      const katselu = new UusiLukioKatselu(page)
      await katselu.goto(oid)
      await katselu.aloitaMuokkaus()

      const ai1 = katselu.kurssi(katselu.oppiaineRivi('AI'), 'ÄI1')
      await katselu.avaaKurssinMuokkausModaali(ai1)

      const accessibilityScanResults = await makeAxeBuilder()
        .exclude('.oppija-haku')
        .analyze()
      expect(accessibilityScanResults.violations).toEqual([])
    })
  })
}

test.describe('Lukiokoulutus 2019: kurssin tietopopup katselutilassa', () => {
  test.use({ storageState: virkailija('pää') })

  // Uusilukio, Ulla (250605A518Y)
  const oid = '1.2.246.562.24.00000000015'

  test.beforeEach(async ({ fixtures }) => {
    await fixtures.reset()
  })

  test('Kurssin osoittaminen hiirellä näyttää Nimi/Laajuus/Pakollinen/Arvosana/Arviointipäivä', async ({
    page
  }) => {
    const katselu = new UusiLukioKatselu(page)
    await katselu.goto(oid)

    const ai = katselu.oppiaineRivi('AI')
    const ai1 = katselu.kurssi(ai, 'ÄI1')
    await ai1.locator('.tunniste').hover()

    const popup = page.locator('.PositionalPopup--open')
    await expect(popup.locator('[data-testid$="popup.nimi"]')).toHaveText(
      'Tekstien tulkinta ja kirjoittaminen'
    )
    // LaajuusView kiinnittää oman testitunnisteensa aina "laajuus.value":ksi
    // riippumatta annetusta testId-propista - olemassa oleva, muuallakin
    // tunnettu oikku jaetussa komponentissa, ei korjattu tämän muutoksen
    // yhteydessä.
    await expect(popup.locator('[data-testid$="laajuus.value"]')).toHaveText(
      '2 op'
    )
    await expect(
      popup.locator('[data-testid$="popup.pakollinen"]')
    ).toHaveText('Kyllä')
    await expect(popup.locator('[data-testid$="popup.arvosana"]')).toHaveText(
      '8'
    )
    await expect(
      popup.locator('[data-testid$="popup.arviointipaiva"]')
    ).toHaveText('4.9.2021')

    // Hiiren siirtäminen pois sulkee popupin.
    await page.mouse.move(0, 0)
    await expect(popup).not.toBeVisible()
  })

  test('Muokkaustilassa kurssin osoittaminen ei avaa popupia', async ({
    page
  }) => {
    const katselu = new UusiLukioKatselu(page)
    await katselu.goto(oid)
    await katselu.aloitaMuokkaus()

    const ai = katselu.oppiaineRivi('AI')
    const ai1 = katselu.kurssi(ai, 'ÄI1')
    await ai1.locator('.tunniste').hover()

    await expect(page.locator('.PositionalPopup--open')).toHaveCount(0)
  })

  test('Suorituskieli ja Kuvaus näkyvät popupissa, kun ne on asetettu', async ({
    page
  }) => {
    const katselu = new UusiLukioKatselu(page)
    await katselu.goto(oid)
    await katselu.aloitaMuokkaus()
    await katselu.poistaViimeisinTila()

    const ai1 = katselu.kurssi(katselu.oppiaineRivi('AI'), 'ÄI1')
    await katselu.muokkaaKurssinSuorituskieltä(ai1, 'ruotsi')

    await katselu.lisääPaikallinenOppiaine({
      koodi: 'PAI',
      nimi: 'Paikallinen oppiaine',
      kuvaus: 'Oppiaineen kuvaus',
      arvosana: '9'
    })
    await katselu.tallenna()

    await katselu.aloitaMuokkaus()
    const paiRivi = katselu.oppiaineRivi('PAI')
    const paikallinenKurssi = await katselu.lisääPaikallinenKurssi(paiRivi, {
      tunniste: 'PA',
      nimi: 'Paikallinen kurssi',
      kuvaus: 'Kurssin kuvaus',
      laajuus: '2'
    })
    await katselu.muokkaaKurssinArvosanaa(paikallinenKurssi, '9')
    await katselu.tallenna()

    const ai1Again = katselu.kurssi(katselu.oppiaineRivi('AI'), 'ÄI1')
    await ai1Again.locator('.tunniste').hover()
    const suorituskieliPopup = page.locator('.PositionalPopup--open')
    await expect(
      suorituskieliPopup.locator('[data-testid$="popup.suorituskieli"]')
    ).toHaveText('ruotsi')
    await page.mouse.move(0, 0)
    await expect(suorituskieliPopup).not.toBeVisible()

    const paKurssi = katselu.kurssi(katselu.oppiaineRivi('PAI'), 'PA')
    await paKurssi.locator('.tunniste').hover()
    const kuvausPopup = page.locator('.PositionalPopup--open')
    await expect(
      kuvausPopup.locator('[data-testid$="popup.kuvaus"]')
    ).toHaveText('Kurssin kuvaus')
  })
})
