import { Locator, Page } from '@playwright/test'
import { expect, test } from './base'
import { kansalainen } from './setup/auth'
import { KoskiKansalainenPage } from './pages/kansalainen/KoskiKansalainenPage'

const oppiaineRivi = (page: Page, koodi: string): Locator =>
  page.locator(`[data-koodiarvo="${koodi}"]`)

const oppiaineenLaajuus = (rivi: Locator): Locator =>
  rivi.locator('.LukionOppiaineet__laajuus').first()

const kurssi = (rivi: Locator, koodi: string): Locator =>
  rivi.locator('li.kurssi').filter({
    has: rivi
      .page()
      .locator('.tunniste', { hasText: new RegExp(`^${koodi}$`) })
  })

test.describe('Omat tiedot: lukio 2019', () => {
  test.beforeEach(async ({ fixtures }) => {
    await fixtures.apiLoginAsUser('kalle', 'kalle')
    await fixtures.reset()
    await fixtures.apiLogout()
  })

  test.describe('Lukion oppimäärä', () => {
    test.use({ storageState: kansalainen('250605A518Y') })

    test('Oppiaineiden kurssit näytetään suoraan auki', async ({ page }) => {
      await page.goto('/koski/omattiedot')
      const kansalainenPage = new KoskiKansalainenPage(page)
      await kansalainenPage.openOpiskeluoikeus(/Lukion oppimäärä/)

      const ai = oppiaineRivi(page, 'AI')
      await expect(ai.locator('.LukionOppiaineet__arvosana')).toHaveText('9')
      await expect(oppiaineenLaajuus(ai)).toHaveText('6')
      await expect(kurssi(ai, 'ÄI1').locator('.arvosana')).toHaveText('8')
    })
  })

  test.describe('Lukion aineopinnot: erityinen tutkinto', () => {
    test.use({ storageState: kansalainen('010705A6119') })

    test('Erityisenä tutkintona suoritetun oppiaineen alaviite ja laajuus näytetään oikein', async ({
      page
    }) => {
      await page.goto('/koski/omattiedot')
      const kansalainenPage = new KoskiKansalainenPage(page)
      await kansalainenPage.openOpiskeluoikeus(/Lukion aineopinnot/)

      const bi = oppiaineRivi(page, 'BI')
      await expect(oppiaineenLaajuus(bi)).toHaveText('6')
      await expect(bi.locator('.footnote-hint')).toBeVisible()

      await expect(
        page.getByText(/erityisenä tutkintona suoritettu oppiaine/i)
      ).toBeVisible()

      await expect(page.locator('.kurssit-yhteensä')).toHaveText(
        'Arvioitujen osasuoritusten laajuus yhteensä: 167,5Hyväksytysti arvioitujen osasuoritusten laajuus yhteensä: 164'
      )
    })
  })
})
