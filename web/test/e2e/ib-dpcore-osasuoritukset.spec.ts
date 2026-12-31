import { Page } from '@playwright/test'
import { expect, test } from './base'
import { virkailija } from './setup/auth'

const coreArvosanat = ['A', 'B', 'C', 'D', 'E', 'F', 'N', 'O', 'P', 'S']

const uusiOppiaineModal = 'oo.0.suoritukset.0.modal'

const täytäExtendedEssay = async (page: Page) => {
  await page
    .getByTestId(`${uusiOppiaineModal}.essayAihe.input`)
    .fill('Esseen aihe')
  const valitse = async (kenttä: string, key: string) => {
    await page
      .getByTestId(`${uusiOppiaineModal}.${kenttä}.input`)
      .last()
      .click()
    await page
      .getByTestId(`${uusiOppiaineModal}.${kenttä}.options.${key}.item`)
      .last()
      .click()
  }
  await valitse('tunniste', 'oppiaineetib_BIO')
  await valitse('taso', 'oppiaineentasoib_HL')
  await valitse('aineryhmä', 'aineryhmaib_4')
}

const coreOppiaineet: Array<{
  koodiarvo: string
  nimi: string
  täytäLisätiedot?: (page: Page) => Promise<void>
}> = [
  { koodiarvo: 'TOK', nimi: 'Theory of knowledge' },
  { koodiarvo: 'CAS', nimi: 'Creativity, activity, service' },
  {
    koodiarvo: 'EE',
    nimi: 'Extended essay',
    täytäLisätiedot: täytäExtendedEssay
  }
]

test.describe('IB DP Core -osasuoritukset', () => {
  test.use({ storageState: virkailija('kalle') })
  const oppijaOid = '1.2.246.562.24.00000000178'

  test.beforeEach(async ({ fixtures, ibOppijaPage }) => {
    await fixtures.reset()
    await ibOppijaPage.goto(oppijaOid)
    await ibOppijaPage.edit()
  })

  for (const { koodiarvo, nimi, täytäLisätiedot } of coreOppiaineet) {
    test(`${nimi}: kurssin voi lisätä ja kurssit käyttävät DP Core -arvosana-asteikkoa`, async ({
      page,
      ibOppijaPage
    }) => {
      const suoritus = ibOppijaPage.$.suoritukset(0)
      await suoritus.addOppiaine.button.click()
      await suoritus.modal.tunniste.set(`oppiaineetib_${koodiarvo}`)
      await täytäLisätiedot?.(page)
      await page.getByTestId(`${uusiOppiaineModal}.submit`).click()

      const rivi = () => page.locator('tr', { hasText: nimi })
      const optionTexts = async (testIdPart: string) =>
        (
          await page
            .locator(`[data-testid*="${testIdPart}.options"]`)
            .first()
            .innerText()
        )
          .split('\n')
          .filter(Boolean)

      await rivi()
        .locator('[data-testid$="arvosana.edit.input"]')
        .first()
        .click()
      expect(await optionTexts('arvosana.edit')).toEqual(coreArvosanat)
      await page.keyboard.press('Escape')

      await rivi().locator('[data-testid$="addKurssi"]').click()
      const modal = 'oo.0.suoritukset.0.oppiaineryhmät.4.oppiaineet.0.modal'
      await page.getByTestId(`${modal}.tunniste.input`).click()
      await page
        .getByTestId(
          `${modal}.tunniste.options.__uusi_paikallinen_ibcore__.item`
        )
        .click()
      await page
        .getByTestId(`${modal}.paikallinenKoulutus.nimi.input`)
        .fill('Essee')
      await page
        .getByTestId(`${modal}.paikallinenKoulutus.koodiarvo.input`)
        .fill('ESS')
      await page
        .getByTestId(`${modal}.paikallinenKoulutus.kuvaus.input`)
        .fill('Esseen kuvaus')
      await page.getByTestId(`${modal}.submit`).click()

      const kurssinArvosana = rivi().locator(
        '[data-testid*="kurssit.0.arvosana.edit.input"]'
      )
      await kurssinArvosana.click()
      expect(await optionTexts('kurssit.0.arvosana.edit')).toEqual(
        coreArvosanat
      )
      await page
        .locator(
          '[data-testid*="kurssit.0.arvosana.edit.options"] >> text=/^A$/'
        )
        .click()

      await ibOppijaPage.tallenna()
      await expect(rivi()).toContainText('ESS')

      // Tallennettu kurssi näkyy valintalistassa kerran
      await ibOppijaPage.edit()
      await rivi().locator('[data-testid$="addKurssi"]').click()
      await page.getByTestId(`${modal}.tunniste.input`).click()
      const valinnat = await page
        .getByTestId(`${modal}.tunniste.options`)
        .innerText()
      expect(valinnat.match(/Essee/g)).toHaveLength(1)
    })
  }
})
