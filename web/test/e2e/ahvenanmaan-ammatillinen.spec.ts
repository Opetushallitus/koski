import { Page } from '@playwright/test'
import { expect, test } from './base'
import { kansalainen, virkailija } from './setup/auth'

/**
 * Testit Ahvenanmaan ammatillisen koulutuksen v2-editorille.
 *
 * Ålänning Ebba (120502A417R) on valmistunut ajoneuvoalan perustutkinnosta
 * Ålands yrkesgymnasiumista. Tutkinto viittaa manner-Suomen perusteeseen
 * OPH-5410-2021, joka on ePerusteiden mockidatassa, joten tutkinnon osat
 * näytetään perusteen ryhmissä.
 *
 * Tutkinnon osat ovat manner-Suomen luokkia ja näytetään manner-Suomen
 * komponenteilla. Päätason suorituksilla ei ole järjestämismuotoja eikä
 * työssäoppimisjaksoja, ja suoritustapa on aina reformi.
 */

const ebba = '1.2.246.562.24.00000000232'

const suoritus = (page: Page, testId: string) =>
  page.getByTestId(`oo.0.suoritukset.0.${testId}`)

const rivi = (page: Page, otsikko: string) =>
  page.locator('.KeyValueRow', {
    has: page.getByText(otsikko, { exact: true })
  })

const lisätietoRivi = (page: Page, otsikko: string) =>
  page.locator('.EditorContainer__lisatiedot > .KeyValueTable > .KeyValueRow', {
    has: page.getByText(otsikko, { exact: true })
  })

const osaRivi = (page: Page, nimi: string) =>
  page.locator('.OsasuoritusRow', {
    has: page
      .locator('.OsasuoritusRow__cellContent')
      .getByText(nimi, { exact: true })
  })

const valitseArvosana = async (
  page: Page,
  kenttä: string,
  arvosana: string
) => {
  await suoritus(page, `${kenttä}.input`).click()
  await suoritus(
    page,
    `${kenttä}.options.Arviointiasteikko ammatillinen 1-5.arviointiasteikkoammatillinen15_${arvosana}.item`
  ).click()
}

const muokkaa = async (page: Page) => {
  await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
  await expect(page.getByTestId('oo.0.opiskeluoikeus.save')).toBeVisible()
}

test.describe('Ahvenanmaan ammatillisen koulutuksen käyttöliittymä', () => {
  test.use({ storageState: virkailija('kalle') })

  test.beforeEach(async ({ fixtures }) => {
    await fixtures.reset()
  })

  test('Näyttää perustutkinnon tiedot ja tutkinnon osat', async ({
    page,
    oppijaPage,
    oppijaPageV2
  }) => {
    await oppijaPage.goto(ebba)

    await expect(page.getByTestId('oo.0.opiskeluoikeus.nimi')).toContainText(
      'Ålands yrkesgymnasium, ajoneuvoalan perustutkinto'
    )
    await expect(page.getByTestId('oo.0.suoritusTabs.0.tab')).toHaveText(
      'Ajoneuvoalan perustutkinto'
    )
    await expect(suoritus(page, 'koulutus')).toHaveText(
      'Ajoneuvoalan perustutkinto'
    )
    await expect(page.locator('.AmmatillinenTutkinto')).toContainText(
      'OPH-5410-2021'
    )
    await expect(suoritus(page, 'suorituskieli.value')).toHaveText('ruotsi')
    await expect(
      suoritus(page, 'suorituksenVahvistus.value.details')
    ).toContainText('Vahvistus: 29.5.2026 Maarianhamina')

    await expect(osaRivi(page, 'Ajoneuvon huoltotyöt')).toBeVisible()
    await expect(
      osaRivi(page, 'Matemaattis-luonnontieteellinen osaaminen')
    ).toBeVisible()
    await expect(suoritus(page, 'yhteensa.1')).toHaveText('55 / 145 osp')
    await expect(suoritus(page, 'yhteensa.2')).toHaveText('37 / 35 osp')

    await oppijaPageV2.openAllOsasuoritukset()
    await expect(
      suoritus(page, 'osasuoritukset.0.properties.toimipiste')
    ).toHaveText('Ålands yrkesgymnasium')
    await expect(
      suoritus(
        page,
        'osasuoritukset.3.properties.osasuoritukset.0.properties.arviointi.0.arvosana'
      )
    ).toHaveText('3')
  })

  test('Muokattavina ovat vain Ahvenanmaan suorituksen ja lisätietojen kentät', async ({
    page,
    oppijaPage
  }) => {
    await oppijaPage.goto(ebba)
    await muokkaa(page)

    await expect(rivi(page, 'Osaamisen hankkimistapa')).toBeVisible()
    await expect(rivi(page, 'Koulutussopimukset')).toBeVisible()
    await expect(rivi(page, 'Painotettu keskiarvo')).toBeVisible()
    await expect(rivi(page, 'Suoritustapa')).toHaveCount(0)
    await expect(rivi(page, 'Järjestämismuodot')).toHaveCount(0)
    await expect(rivi(page, 'Työssäoppimisjaksot')).toHaveCount(0)
    // Vain tutkinnon osan/osien suorituksella olevia kenttiä ei näytetä
    await expect(rivi(page, 'Toinen tutkintonimike')).toHaveCount(0)

    await expect(
      page.locator(
        '.EditorContainer__lisatiedot > .KeyValueTable > .KeyValueRow'
      )
    ).toHaveCount(2)
    await expect(lisätietoRivi(page, 'Ulkomaanjaksot')).toBeVisible()
    await expect(
      lisätietoRivi(page, 'Siirtynyt tutkinnon uusiin perusteisiin')
    ).toBeVisible()
  })

  test('Tunnustetulle osaamiselle ei kysytä rahoituksen piirissä -tietoa', async ({
    page,
    oppijaPage,
    oppijaPageV2
  }) => {
    await oppijaPage.goto(ebba)
    await muokkaa(page)
    await suoritus(page, 'osasuoritukset.0.expand').click()
    await suoritus(
      page,
      'osasuoritukset.0.properties.tunnustettu.edit.add'
    ).click()
    await suoritus(
      page,
      'osasuoritukset.0.properties.tunnustettu.edit.selite.input'
    ).fill('Tunnustettu aiemmasta tutkinnosta')
    await expect(
      page.getByText('Rahoituksen piirissä', { exact: true })
    ).toHaveCount(0)

    await oppijaPageV2.tallenna()
    await expect(
      suoritus(page, 'osasuoritukset.0.properties.tunnustettu.selite')
    ).toHaveText('Tunnustettu aiemmasta tutkinnosta')
    await expect(
      suoritus(page, 'osasuoritukset.0.properties.tunnustettu.rahoituksenPiirissä')
    ).toHaveCount(0)
  })

  test('Tutkinnon osan lisäys tallentuu', async ({
    page,
    oppijaPage,
    oppijaPageV2
  }) => {
    await oppijaPage.goto(ebba)
    await muokkaa(page)

    // Ensimmäinen valikko on Ammatilliset tutkinnon osat -ryhmän.
    await suoritus(page, 'uusi-muu-tutkinnonosa.input').first().click()
    await suoritus(page, 'uusi-muu-tutkinnonosa.options.106883.item')
      .first()
      .click()
    // Vahvistetulla suorituksella ei saa olla arvioimattomia osia.
    await valitseArvosana(page, 'osasuoritukset.5.arvosana', '4')
    await oppijaPageV2.tallenna()

    await expect(
      osaRivi(page, 'Sähkö- ja hybridiajoneuvon huoltotyö').getByLabel(
        'Suoritus valmis'
      )
    ).toBeVisible()
    await expect(suoritus(page, 'osasuoritukset.5.arvosana.value')).toHaveText(
      '4'
    )
  })

  test('Toisesta tutkinnosta lisätyn osan tutkinto näytetään tutkinnon perusteena', async ({
    page,
    oppijaPage
  }) => {
    await oppijaPage.goto(ebba)
    await muokkaa(page)

    await page
      .getByRole('button', { name: 'Lisää tutkinnon osa toisesta tutkinnosta' })
      .first()
      .click()
    const modal = page.locator('.Modal')
    await expect(
      modal.getByText('Tutkinnon peruste', { exact: true })
    ).toBeVisible()
    await expect(modal.getByText('Tutkinto', { exact: true })).toHaveCount(0)

    await suoritus(page, 'modal.tutkinto.input').fill('auto')
    await suoritus(
      page,
      'modal.tutkinto.options.351301_39/011/2014.item'
    ).click()
    await suoritus(
      page,
      'modal.uusi-muu-tutkinnonosa-toisesta-tutkinnosta.input'
    ).click()
    await suoritus(
      page,
      'modal.uusi-muu-tutkinnonosa-toisesta-tutkinnosta.options.100021.item'
    ).click()
    await suoritus(page, 'modal.confirm').click()

    // Lisätty rivi avautuu valmiiksi
    const osa = suoritus(page, 'osasuoritukset.5.properties.tutkintoNimi')
    await expect(osa).toHaveText('Autoalan perustutkinto')
    await expect(
      page
        .locator('.OsasuoritusProperty', { has: osa })
        .getByText('Tutkinnon peruste', { exact: true })
    ).toBeVisible()
  })

  test('Lukio-opinto lisätään ilman perustetta', async ({
    page,
    oppijaPage,
    oppijaPageV2
  }) => {
    await oppijaPage.goto(ebba)
    await muokkaa(page)

    await suoritus(page, 'uusi-jatko-opintovalmiuksia').first().click()
    await page.getByRole('button', { name: 'Lisää lukio-opinto' }).click()
    const modal = page.locator('.Modal')
    await modal.locator('input').fill('Högskoleförberedande studier')
    await expect(modal.getByText('Peruste', { exact: true })).toHaveCount(0)
    await modal.getByRole('button', { name: 'Lisää' }).click()
    // Vahvistetulla suorituksella ei saa olla arvioimattomia osia.
    await valitseArvosana(
      page,
      'osasuoritukset.5.properties.osasuoritukset.0.arvosana',
      '4'
    )
    await oppijaPageV2.tallenna()

    await expect(osaRivi(page, 'Högskoleförberedande studier')).toBeVisible()
  })
})

test.describe('Ahvenanmaan ammatillinen koulutus kansalaisen näkymässä', () => {
  test.use({ storageState: kansalainen('120502A417R') })

  test.beforeEach(async ({ fixtures }) => {
    await fixtures.apiLoginAsUser('kalle', 'kalle')
    await fixtures.reset()
    await fixtures.apiLogout()
  })

  test('Näyttää tutkinnon ja tutkinnon osat', async ({
    page,
    kansalainenPage
  }) => {
    await kansalainenPage.goto()
    await kansalainenPage.openOpiskeluoikeusByIndex(0)

    await expect(suoritus(page, 'koulutus')).toHaveText(
      'Ajoneuvoalan perustutkinto'
    )
    await expect(osaRivi(page, 'Ajoneuvon huoltotyöt')).toBeVisible()
    await expect(page.getByTestId('oo.0.opiskeluoikeus.edit')).toHaveCount(0)
  })
})
