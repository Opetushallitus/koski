import { expect, test } from './base'
import { virkailija } from './setup/auth'

test.describe('Lukiokoulutus 2019: moduulin osaamisen tunnustaminen', () => {
  test.use({ storageState: virkailija('pää') })

  // Uusilukio, Ulla (250605A518Y)
  const oid = '1.2.246.562.24.00000000015'

  test.beforeEach(async ({ fixtures, page }) => {
    await fixtures.reset()
    const params = new URLSearchParams({ 'lukio-v2': 'true' })
    await page.goto(`/koski/oppija/${oid}?${params.toString()}`)
    await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
    await page
      .locator(
        '[data-testid^="oo.0.opiskeluoikeus.tila.edit.items."][data-testid$=".remove"]'
      )
      .click()
  })

  test('Osaamisen tunnustaminen voidaan lisätä kurssille', async ({
    page
  }) => {
    const ai = page.locator('[data-koodiarvo="AI"]')
    const ai1 = ai.locator('li.kurssi').filter({
      has: page.locator('.tunniste', { hasText: /^ÄI1$/ })
    })

    await ai1.locator('.tunniste').click()
    const modaali = page.locator('[role="dialog"]')

    // Alussa ei ole osaamisen tunnustamistietoa, näytetään lisäysmahdollisuus.
    await expect(
      modaali.locator('[data-testid$=".tunnustettu.edit.add"]')
    ).toBeVisible()
    await expect(
      modaali.locator('[data-testid$=".tunnustettu.edit.selite.input"]')
    ).toHaveCount(0)

    await modaali.locator('[data-testid$=".tunnustettu.edit.add"]').click()
    await modaali
      .locator('[data-testid$=".tunnustettu.edit.selite.input"]')
      .fill('Tunnustettu aiemmasta opinnosta')
    await modaali
      .locator('[data-testid$=".tunnustettu.edit.bool.label"]')
      .click()
    await modaali.getByRole('button', { name: 'Sulje' }).click()

    await page.getByTestId('oo.0.opiskeluoikeus.save').click()
    await expect(page.getByTestId('oo.0.opiskeluoikeus.edit')).toBeVisible({
      timeout: 15000
    })

    const ai1Again = page
      .locator('[data-koodiarvo="AI"]')
      .locator('li.kurssi')
      .filter({ has: page.locator('.tunniste', { hasText: /^ÄI1$/ }) })
    await ai1Again.locator('.tunniste').hover()
    await expect(
      ai1Again.locator('[data-testid$=".tunnustettu.selite"]')
    ).toHaveText('Tunnustettu aiemmasta opinnosta')
    await expect(
      ai1Again.locator('[data-testid$=".tunnustettu.rahoituksenPiirissä"]')
    ).toHaveText('Kyllä')
  })

  test('Osaamisen tunnustaminen voidaan poistaa kurssilta', async ({
    page
  }) => {
    const ai2 = page
      .locator('[data-koodiarvo="AI"]')
      .locator('li.kurssi')
      .filter({ has: page.locator('.tunniste', { hasText: /^ÄI2$/ }) })

    await ai2.locator('.tunniste').click()
    let modaali = page.locator('[role="dialog"]')
    await modaali.locator('[data-testid$=".tunnustettu.edit.add"]').click()
    await modaali
      .locator('[data-testid$=".tunnustettu.edit.selite.input"]')
      .fill('Tunnustettu, poistetaan kohta')
    await modaali.getByRole('button', { name: 'Sulje' }).click()
    await page.getByTestId('oo.0.opiskeluoikeus.save').click()
    await expect(page.getByTestId('oo.0.opiskeluoikeus.edit')).toBeVisible({
      timeout: 15000
    })

    const ai2Again = page
      .locator('[data-koodiarvo="AI"]')
      .locator('li.kurssi')
      .filter({ has: page.locator('.tunniste', { hasText: /^ÄI2$/ }) })
    await ai2Again.locator('.tunniste').hover()
    await expect(
      ai2Again.locator('[data-testid$=".tunnustettu.selite"]')
    ).toHaveText('Tunnustettu, poistetaan kohta')
    await page.mouse.move(0, 0)

    // Tallennuksen jälkeen palataan katselutilaan - kurssin tiedot
    // muokattavaksi avaava klikkaus toimii vain muokkaustilassa.
    await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
    await ai2Again.locator('.tunniste').click()
    modaali = page.locator('[role="dialog"]')
    await expect(modaali).toBeVisible()
    await page.waitForTimeout(300)
    await modaali.getByRole('button', { name: 'Poista' }).click()
    await modaali.getByRole('button', { name: 'Sulje' }).click()
    await page.getByTestId('oo.0.opiskeluoikeus.save').click()
    await expect(page.getByTestId('oo.0.opiskeluoikeus.edit')).toBeVisible({
      timeout: 15000
    })

    const ai2Final = page
      .locator('[data-koodiarvo="AI"]')
      .locator('li.kurssi')
      .filter({ has: page.locator('.tunniste', { hasText: /^ÄI2$/ }) })
    await ai2Final.locator('.tunniste').hover()
    await expect(
      ai2Final.locator('[data-testid$=".tunnustettu.selite"]')
    ).toHaveCount(0)
  })
})
