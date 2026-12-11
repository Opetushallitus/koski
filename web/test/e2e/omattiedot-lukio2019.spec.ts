import { Locator, Page } from '@playwright/test'
import { expect, test } from './base'
import { kansalainen } from './setup/auth'
import { KoskiKansalainenPage } from './pages/kansalainen/KoskiKansalainenPage'

// Uudella käyttöliittymällä ei ole omaa mobiilimurtokohtaa - LukioEditor.less
// ei sisällä yhtäkään media querya, eikä kurssilistalla ole avaa/sulje-tilaa -
// sisältö ja käyttäytyminen ovat kapealla näytölläkin identtiset
// työpöytänäkymän kanssa. Erillinen mobiilileveydellä ajettava, uutta
// käyttöliittymää ajava testi toistaisi siis jo olemassa olevan
// työpöytätestin ilman lisäarvoa.
//
// Vanhalla käyttöliittymällä mobiilinäkymän avaa/sulje-käyttäytyminen
// (OmatTiedotKurssit.jsx, table.kurssilista-mobile) on sitä vastoin edelleen
// aidosti olemassa ja käytössä - testi oli jo kerran porttattu Mocha-
// testisarjasta (TOR-2777, e45d3c64b8), mutta hävisi vahingossa kun tämä
// tiedosto rakennettiin uudelleen VANHA/UUSI-silmukkamuotoon lukio-v2-
// editorin rakentamisen yhteydessä (7e982233c9). Palautettu alla erillisenä,
// vain vanhaa käyttöliittymää ajavana testinä.

type OmatTiedotKatselu = {
  nimi: string
  goto: (page: Page) => Promise<void>
  oppiaineRivi: (page: Page, koodi: string, nimiSisältää: string) => Locator
  oppiaineenArvosana: (rivi: Locator) => Locator
  oppiaineenLaajuus: (rivi: Locator) => Locator
  oppiaineenLaajuusTeksti: (arvo: string) => string
  kurssi: (rivi: Locator, koodi: string) => Locator
  erityinenTutkintoLegend: (page: Page) => Locator
  kurssitYhteensä: (page: Page) => Locator
  // Formatoitu eri tavalla kuin muut laajuustekstit - "yhteensä"-luvut
  // sisältävät desimaalin aina (ks. removeFloatingPointDrift-kutsuva koodi),
  // kun taas pelkkä kokonaisluku formatoidaan ilman trailing ,0:aa.
  kurssitYhteensäTeksti: string
}

const VANHA: OmatTiedotKatselu = {
  nimi: 'Vanha käyttöliittymä',
  goto: async (page) => {
    await page.goto('/koski/omattiedot')
  },
  oppiaineRivi: (page, _koodi, nimiSisältää) =>
    page
      .locator('table.omattiedot-suoritukset tr.oppiaine-header')
      .filter({ hasText: nimiSisältää }),
  oppiaineenArvosana: (rivi) => rivi.locator('.arvosana'),
  oppiaineenLaajuus: (rivi) => rivi.locator('.laajuus'),
  oppiaineenLaajuusTeksti: (arvo) => `(${arvo} opintopistettä)`,
  kurssi: (rivi, koodi) =>
    rivi
      .locator('xpath=following-sibling::tr[1]')
      .locator('li.kurssi')
      .filter({
        has: rivi.page().getByRole('button', { name: koodi, exact: true })
      }),
  erityinenTutkintoLegend: (page) =>
    page.getByText('** = erityisenä tutkintona suoritettu oppiaine'),
  kurssitYhteensä: (page) => page.locator('.kurssit-yhteensä'),
  kurssitYhteensäTeksti:
    'Arvioitujen osasuoritusten laajuus yhteensä: 167,5Hyväksytysti arvioitujen osasuoritusten laajuus yhteensä: 164,0'
}

const UUSI: OmatTiedotKatselu = {
  nimi: 'Uusi käyttöliittymä',
  goto: async (page) => {
    const params = new URLSearchParams({ 'lukio-v2': 'true' })
    await page.goto(`/koski/omattiedot?${params.toString()}`)
  },
  oppiaineRivi: (page, koodi) => page.locator(`[data-koodiarvo="${koodi}"]`),
  oppiaineenArvosana: (rivi) => rivi.locator('.LukionOppiaineet__arvosana'),
  oppiaineenLaajuus: (rivi) =>
    rivi.locator('.LukionOppiaineet__laajuus').first(),
  oppiaineenLaajuusTeksti: (arvo) => arvo,
  kurssi: (rivi, koodi) =>
    rivi.locator('li.kurssi').filter({
      has: rivi
        .page()
        .locator('.tunniste', { hasText: new RegExp(`^${koodi}$`) })
    }),
  erityinenTutkintoLegend: (page) =>
    page.getByText(/erityisenä tutkintona suoritettu oppiaine/i),
  kurssitYhteensä: (page) => page.locator('.kurssit-yhteensä'),
  kurssitYhteensäTeksti:
    'Arvioitujen osasuoritusten laajuus yhteensä: 167,5Hyväksytysti arvioitujen osasuoritusten laajuus yhteensä: 164'
}

for (const katselu of [VANHA, UUSI]) {
  test.describe(`Omat tiedot: lukio 2019, ${katselu.nimi}`, () => {
    test.beforeEach(async ({ fixtures }) => {
      await fixtures.apiLoginAsUser('kalle', 'kalle')
      await fixtures.reset()
      await fixtures.apiLogout()
    })

    test.describe('Lukion oppimäärä', () => {
      test.use({ storageState: kansalainen('250605A518Y') })

      test('Oppiaineiden kurssit näytetään suoraan auki', async ({
        page
      }) => {
        await katselu.goto(page)
        const kansalainenPage = new KoskiKansalainenPage(page)
        await kansalainenPage.openOpiskeluoikeus(/Lukion oppimäärä/)

        const ai = katselu.oppiaineRivi(page, 'AI', 'Äidinkieli')
        await expect(katselu.oppiaineenArvosana(ai)).toHaveText('9')
        await expect(katselu.oppiaineenLaajuus(ai)).toHaveText(
          katselu.oppiaineenLaajuusTeksti('6')
        )

        // Kurssit näkyvät suoraan ilman erillistä avaamista, sekä vanhassa
        // että uudessa käyttöliittymässä (uudella ei edes ole muuta tilaa).
        const äi1 = katselu.kurssi(ai, 'ÄI1')
        await expect(äi1.locator('.arvosana')).toHaveText('8')
      })
    })

    test.describe('Lukion aineopinnot: erityinen tutkinto', () => {
      test.use({ storageState: kansalainen('010705A6119') })

      test('Erityisenä tutkintona suoritetun oppiaineen alaviite ja laajuus näytetään oikein', async ({
        page
      }) => {
        await katselu.goto(page)
        const kansalainenPage = new KoskiKansalainenPage(page)
        await kansalainenPage.openOpiskeluoikeus(/Lukion aineopinnot/)

        const bi = katselu.oppiaineRivi(page, 'BI', 'Biologia')
        await expect(katselu.oppiaineenLaajuus(bi)).toHaveText(
          katselu.oppiaineenLaajuusTeksti('6')
        )
        await expect(bi.locator('.footnote-hint')).toBeVisible()

        await expect(katselu.erityinenTutkintoLegend(page)).toBeVisible()

        await expect(katselu.kurssitYhteensä(page)).toHaveText(
          katselu.kurssitYhteensäTeksti
        )
      })
    })
  })
}

test.describe('Omat tiedot: lukio 2019, Vanha käyttöliittymä, mobiilinäkymä', () => {
  test.use({ storageState: kansalainen('250605A518Y') })

  test.beforeEach(async ({ fixtures }) => {
    await fixtures.apiLoginAsUser('kalle', 'kalle')
    await fixtures.reset()
    await fixtures.apiLogout()
  })

  test('Oppiaineen kurssit avautuvat klikkaamalla', async ({ page }) => {
    await page.setViewportSize({ width: 375, height: 800 })
    await VANHA.goto(page)
    const kansalainenPage = new KoskiKansalainenPage(page)
    await kansalainenPage.openOpiskeluoikeus(/Lukion oppimäärä/)

    const ai = VANHA.oppiaineRivi(page, 'AI', 'Äidinkieli')
    await ai.click()

    const aiKurssit = ai
      .locator('xpath=following-sibling::tr[1]')
      .locator('table.kurssilista-mobile')
    const äi1 = aiKurssit.locator('tr.kurssi').filter({ hasText: /^ÄI1\s/ })
    await expect(äi1.locator('.arvosana')).toHaveText('8')
    const äi2 = aiKurssit.locator('tr.kurssi').filter({ hasText: /^ÄI2\s/ })
    await expect(äi2.locator('.arvosana')).toHaveText('8')
  })
})
