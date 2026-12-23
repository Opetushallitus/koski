import { expect, test } from './base'
import { kansalainen, virkailija } from './setup/auth'

/**
 * Testit Ahvenanmaan perusopetuksen v2-editorille.
 *
 * Åländsk Alina (150510A0873) on valmistunut Ahvenanmaan perusopetuksen
 * oppilas. Esimerkkidata noudattaa manner-Suomen mallia: päättövuoden (9. lk)
 * vuosiluokan suoritus on tyhjä ja lopulliset arvosanat ovat päättötodistuksella
 * (Avgångsbetyg). Edellinen lukuvuositodistus (8. lk) sisältää oppiaineet
 * arvosanoineen.
 *
 * Suoritukset lajitellaan: 0 = Avgångsbetyg (oppimäärä, vahvistettu, joten
 * oletustabi), 1 = 9. vuosiluokka (tyhjä), 2 = 8. vuosiluokka (läsårsbetyg
 * arvosanoineen).
 *
 * Erot manner-Suomen perusopetukseen:
 *  - Arviointiasteikko 4-10 / G-D-U (ahvenanmaanarviointiasteikkoyleissivistava),
 *    sekä numeeriset että sanalliset arvosanat samassa pudotusvalikossa.
 *  - Käyttäytymisen sijaan "Ansvar och samarbete" (vastuuJaYhteistyöArvio),
 *    jonka ainoa sallittu arvo on G.
 *  - Lisätiedoissa kotiopetusjaksot ja muille kuin oppivelvollisille alkuvaihe.
 */

const oppijaOid = '1.2.246.562.24.00000000190'
const url = `${oppijaOid}?opiskeluoikeudenTyyppi=ahvenanmaanperusopetus`

// Åländsk Anders on muu kuin oppivelvollinen: opiskeluoikeudella on vain
// päättötodistuksen suoritus (ahvenanmaanperusopetuksenoppimaaraaikuiset) eikä
// yhtään vuosiluokkaa.
const aikuisopiskelijaOid = '1.2.246.562.24.00000000193'
const aikuisopiskelijaUrl = `${aikuisopiskelijaOid}?opiskeluoikeudenTyyppi=ahvenanmaanperusopetus`

const övernäsSkola = '1.2.246.562.10.31756453904'

const editButton = 'oo.0.opiskeluoikeus.edit'
const saveButton = 'oo.0.opiskeluoikeus.save'

// 8. vuosiluokan läsårsbetyg sisältää oppiaineet arvosanoineen (ei oletustabi).
const avgångsbetygTab = 'oo.0.suoritusTabs.0.tab'
const ysiluokkaTab = 'oo.0.suoritusTabs.1.tab'
const vuosiluokkaTab = 'oo.0.suoritusTabs.2.tab'

const ensimmäisenOppiaineenArvosanaView =
  'oo.0.suoritukset.2.osasuoritukset.0.arvosana.value'
const ensimmäisenOppiaineenArvosanaEdit =
  'oo.0.suoritukset.2.osasuoritukset.0.arvosana.edit.input'

test.describe('Ahvenanmaan perusopetuksen käyttöliittymä', () => {
  test.use({ storageState: virkailija('kalle') })

  test('Näyttää oppimäärän ja vuosiluokan suoritukset arvosanoineen', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    await fixtures.reset()
    await oppijaPage.goto(url)

    // Tabin nimi seuraa käyttöliittymän kieltä (testeissä suomi).
    await expect(page.getByTestId('oo.0.suoritusTabs.0.tab')).toContainText(
      'Päättötodistus'
    )
    await expect(page.getByTestId('oo.0.suoritusTabs.1.tab')).toContainText(
      '9. vuosiluokka'
    )
    await expect(page.getByTestId('oo.0.suoritusTabs.2.tab')).toContainText(
      '8. vuosiluokka'
    )

    // Vahvistettu päättötodistus on oletustabi.
    await expect(page.getByTestId('oo.0.suoritukset.0.koulutus')).toBeVisible()

    // 9. vuosiluokan oppiaineita ei näytetä, koska oppilas ei jää luokalle:
    // päättövuoden arvosanat ovat päättötodistuksella (kuten manner-Suomessa).
    await page.getByTestId(ysiluokkaTab).click()
    await expect(page.getByTestId('oo.0.suoritukset.1.koulutus')).toHaveText(
      '9. vuosiluokka'
    )
    await expect(page.locator('.oppiaineet')).toHaveCount(0)

    // 8. luokan läsårsbetyg sen sijaan sisältää oppiaineet arvosanoineen
    // (Ruotsi = 9).
    await page.getByTestId(vuosiluokkaTab).click()
    await expect(page.getByTestId('oo.0.suoritukset.2.koulutus')).toHaveText(
      '8. vuosiluokka'
    )
    await expect(page.locator('.oppiaineet')).toBeVisible()
    await expect(
      page.locator('.perusopetuksen-arviointiasteikko')
    ).toContainText('Arvostelu 4–10, G (hyväksytty/suoritettu), D (osallistunut) tai U (hylätty)')
    await expect(
      page.getByTestId(ensimmäisenOppiaineenArvosanaView)
    ).toContainText('9')

    // Avgångsbetyg (oppimäärä) sisältää lopulliset arvosanat.
    await page.getByTestId(avgångsbetygTab).click()
    await expect(page.getByTestId('oo.0.suoritukset.0.koulutus')).toHaveText(
      'Perusopetus'
    )
    await expect(
      page.getByTestId('oo.0.suoritukset.0.koulutuskoodi')
    ).toHaveText('201101')
    await expect(
      page.getByTestId('oo.0.suoritukset.0.suoritustapa.value')
    ).toContainText('Koulutus')
    await expect(
      page.getByTestId('oo.0.suoritukset.0.osasuoritukset.0.arvosana.value')
    ).toContainText('9')

    // Peruste näkyy linkkinä Ahvenanmaan opsiin (laroplan.ax).
    await expect(
      page.locator('a[href="https://www.laroplan.ax/laroplan-grundskolan"]')
    ).toContainText('ÅLR2020/9841')
  })

  test('9. vuosiluokan vahvistuksella ei näytetä seuraavalle luokalle siirtymistä', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    await fixtures.reset()
    await oppijaPage.goto(url)

    // Vahvistetulta 9. vuosiluokalta ei siirrytä seuraavalle luokalle, kuten
    // manner-Suomessa.
    await page.getByTestId(ysiluokkaTab).click()
    await expect(
      page.getByTestId('oo.0.suoritukset.1.suorituksenVahvistus.value.details')
    ).toContainText('Vahvistus: 4.6.2026')
    await expect(
      page.getByTestId(
        'oo.0.suoritukset.1.suorituksenVahvistus.value.luokalleSiirtyminen'
      )
    ).toHaveCount(0)

    // Muilla vuosiluokilla siirtyminen näytetään.
    await page.getByTestId(vuosiluokkaTab).click()
    await expect(
      page.getByTestId(
        'oo.0.suoritukset.2.suorituksenVahvistus.value.luokalleSiirtyminen'
      )
    ).toHaveText('Siirretään seuraavalle luokalle')
  })

  test('9. vuosiluokan merkitse valmiiksi -dialogissa ei ole siirtovalintaa', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    await fixtures.reset()
    await oppijaPage.goto(url)
    await page.getByTestId(ysiluokkaTab).click()
    await page.getByTestId(editButton).click()

    const ysiluokanVahvistus = 'oo.0.suoritukset.1.suorituksenVahvistus.edit'
    const kasiluokanVahvistus = 'oo.0.suoritukset.2.suorituksenVahvistus.edit'

    // Luokalle jäänti näytetään 9. vuosiluokallakin.
    await page.getByTestId('oo.0.suoritukset.1.jääLuokalle.edit.input').click()
    await expect(
      page.getByTestId(`${ysiluokanVahvistus}.luokalleSiirtyminen`)
    ).toHaveText('Oppilas jää luokalle')

    // Valmistunut-jakso estää vahvistuksen poiston.
    await page
      .getByTestId('oo.0.opiskeluoikeus.tila.edit.items.1.remove')
      .click()

    await page
      .getByTestId(`${ysiluokanVahvistus}.merkitseKeskeneräiseksi`)
      .click()
    await page.getByTestId(`${ysiluokanVahvistus}.merkitseValmiiksi`).click()
    await expect(
      page.getByTestId(`${ysiluokanVahvistus}.modal.submit`)
    ).toBeVisible()
    await expect(
      page.getByTestId(`${ysiluokanVahvistus}.modal.luokalleSiirtyminen`)
    ).toHaveCount(0)
    await page.getByTestId(`${ysiluokanVahvistus}.modal.cancel`).click()

    // 8. vuosiluokan dialogissa valinta on.
    await page.getByTestId(vuosiluokkaTab).click()
    await page
      .getByTestId(`${kasiluokanVahvistus}.merkitseKeskeneräiseksi`)
      .click()
    await page.getByTestId(`${kasiluokanVahvistus}.merkitseValmiiksi`).click()
    await expect(
      page.getByTestId(`${kasiluokanVahvistus}.modal.luokalleSiirtyminen`)
    ).toContainText('Siirretään seuraavalle luokalle')
  })

  test('Muun kuin oppivelvollisen suorituksella näytetään sitä koskeva rivi', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    await fixtures.reset()
    await oppijaPage.goto(aikuisopiskelijaUrl)

    // Suorituksen tyyppi ei muuten näy käyttöliittymässä: koulutus, koodiarvo ja
    // välilehden nimi ovat samat kuin oppivelvollisten päättötodistuksella.
    await expect(page.getByTestId('oo.0.suoritusTabs.0.tab')).toContainText(
      'Päättötodistus'
    )
    await expect(page.getByTestId('oo.0.suoritukset.0.koulutus')).toHaveText(
      'Perusopetus'
    )
    await expect(
      page.getByTestId('oo.0.suoritukset.0.muutKuinOppivelvolliset')
    ).toHaveText('Kyllä')
    await expect(
      page.getByText('Perusopetus muille kuin oppivelvollisille')
    ).toBeVisible()

    // Oppivelvollisen päättötodistuksella riviä ei näytetä.
    await oppijaPage.goto(url)
    await page.getByTestId(avgångsbetygTab).click()
    await expect(
      page.getByTestId('oo.0.suoritukset.0.muutKuinOppivelvolliset')
    ).toHaveCount(0)
  })

  test('Muun kuin oppivelvollisen päättötodistuksella näytetään alkamispäivä ja alkuvaihe', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    await fixtures.reset()
    await oppijaPage.goto(aikuisopiskelijaUrl)

    // Alkamispäivä on päättövaiheen alku. Opiskelija aloitti alkuvaiheesta
    // opiskeluoikeuden alkaessa, joten päivät eroavat.
    await expect(
      page.getByTestId('oo.0.suoritukset.0.alkamispäivä.value')
    ).toHaveText('15.8.2025')
    await expect(
      page.getByTestId('oo.0.suoritukset.0.suoritustapa.value')
    ).toContainText('Koulutus')
    await expect(
      page.getByTestId('oo.0.opiskeluoikeus.lisätiedot.alkuvaihe.alku')
    ).toContainText('15.8.2024')
    await expect(
      page.getByTestId('oo.0.opiskeluoikeus.lisätiedot.alkuvaihe.loppu')
    ).toContainText('4.6.2025')
  })

  test('Muun kuin oppivelvollisen tyhjälle päättötodistukselle ei tarjota toiminta-alueita', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    test.setTimeout(60000)
    await fixtures.reset()
    await oppijaPage.goto(aikuisopiskelijaUrl)
    await page.getByTestId(editButton).click()

    const poistot = page.locator(
      '[data-testid^="oo.0.suoritukset.0.osasuoritukset."][data-testid$=".delete"]'
    )
    for (let n = await poistot.count(); n > 0; n--) {
      await poistot.first().click()
      await expect(poistot).toHaveCount(n - 1)
    }

    await expect(page.getByTestId('oppiaineet-pakolliset')).toBeVisible()
    await expect(
      page.getByTestId('oo.0.suoritukset.0.kirjaustapa')
    ).toHaveCount(0)
  })

  test('Muun kuin oppivelvollisen päättötodistuksen arvosanoja ei näytetä ennen vahvistusta', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    await fixtures.reset()
    await oppijaPage.goto(aikuisopiskelijaUrl)

    const arvosanat = page.locator(
      '[data-testid^="oo.0.suoritukset.0.osasuoritukset."][data-testid$=".arvosana.value"]'
    )
    await expect(arvosanat.first()).toBeVisible()

    // Merkitään päättötodistus keskeneräiseksi: valmistunut-jakso estää
    // vahvistuksen poiston, joten se poistetaan ensin.
    await page.getByTestId(editButton).click()
    await page
      .getByTestId('oo.0.opiskeluoikeus.tila.edit.items.1.remove')
      .click()
    await page
      .getByTestId(
        'oo.0.suoritukset.0.suorituksenVahvistus.edit.merkitseKeskeneräiseksi'
      )
      .click()
    await page.getByTestId(saveButton).click()
    await expect(page.getByTestId(editButton)).toBeVisible({ timeout: 15000 })

    await expect(arvosanat).toHaveCount(0)
  })

  test('Arvosanavalikko tarjoaa sekä numeeriset (4-10) että sanalliset (G/D/U) arvosanat', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    await fixtures.reset()
    await oppijaPage.goto(url)
    await page.getByTestId(vuosiluokkaTab).click()
    await page.getByTestId(editButton).click()

    await page.getByTestId(ensimmäisenOppiaineenArvosanaEdit).click()
    const options = page.locator('.Select__optionLabel')
    await expect(options.filter({ hasText: /^10$/ })).toBeVisible()
    await expect(options.filter({ hasText: /^4$/ })).toBeVisible()
    await expect(options.filter({ hasText: /^G$/ })).toBeVisible()
    await expect(options.filter({ hasText: /^U$/ })).toBeVisible()
  })

  test('Sanallisen arvosanan (G) valinta ja tallennus', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    test.setTimeout(60000)
    await fixtures.reset()
    await oppijaPage.goto(url)
    await page.getByTestId(vuosiluokkaTab).click()
    await page.getByTestId(editButton).click()

    await page.getByTestId(ensimmäisenOppiaineenArvosanaEdit).click()
    await page
      .locator('.Select__optionLabel')
      .filter({ hasText: /^G$/ })
      .first()
      .click()

    await page.getByTestId(saveButton).click()
    await expect(page.getByTestId(editButton)).toBeVisible({ timeout: 15000 })
    await page.getByTestId(vuosiluokkaTab).click()
    await expect(
      page.getByTestId(ensimmäisenOppiaineenArvosanaView)
    ).toHaveText('G')
  })

  test('Vastuu ja yhteistyö (Ansvar och samarbete) -arvion lisäys ja tallennus', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    test.setTimeout(60000)
    await fixtures.reset()
    await oppijaPage.goto(url)
    // Ansvar och samarbete annetaan lukuvuositodistuksella (8. lk), ei
    // päättötodistuksella.
    await page.getByTestId(vuosiluokkaTab).click()
    await page.getByTestId(editButton).click()

    // Lisätään arvio: ainoa sallittu arvo on G (godkänd).
    await page.getByTestId('oo.0.suoritukset.2.vastuuJaYhteistyo.lisaa').click()
    await expect(
      page.getByTestId('oo.0.suoritukset.2.vastuuJaYhteistyo.arvosana')
    ).toHaveText('G')

    await page.getByTestId(saveButton).click()
    await expect(page.getByTestId(editButton)).toBeVisible({ timeout: 15000 })

    // Arvio säilyy tallennuksen ja sivun uudelleenlatauksen yli.
    await oppijaPage.goto(url)
    await page.getByTestId(vuosiluokkaTab).click()
    await expect(
      page.getByTestId('oo.0.suoritukset.2.vastuuJaYhteistyo.arvosana')
    ).toHaveText('G')
  })

  test('Lisätiedot: kotiopetusjakson lisäys ja tallennus', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    test.setTimeout(60000)
    await fixtures.reset()
    await oppijaPage.goto(url)
    await page.getByTestId(editButton).click()

    const kotiopetusRivi = page
      .locator('.EditorContainer__lisatiedot .KeyValueRow')
      .filter({ hasText: 'Kotiopetusjaksot' })
    await kotiopetusRivi
      .getByRole('button', { name: 'Lisää', exact: true })
      .click()

    await page
      .getByTestId(
        'oo.0.opiskeluoikeus.lisätiedot.kotiopetusjaksot.0.aikajakso.alku.input'
      )
      .fill('1.1.2020')
    await page
      .getByTestId(
        'oo.0.opiskeluoikeus.lisätiedot.kotiopetusjaksot.0.aikajakso.loppu.input'
      )
      .fill('31.5.2020')

    await page.getByTestId(saveButton).click()
    await expect(page.getByTestId(editButton)).toBeVisible({ timeout: 15000 })

    await expect(
      page.getByTestId('oo.0.opiskeluoikeus.lisätiedot.kotiopetusjaksot.0.alku')
    ).toContainText('1.1.2020')
  })

  test('Lisätiedot: muun kuin oppivelvollisen alkuvaiheen poisto, lisäys ja tallennus', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    test.setTimeout(60000)
    await fixtures.reset()
    await oppijaPage.goto(aikuisopiskelijaUrl)
    await page.getByTestId(editButton).click()

    const alkuvaiheRivi = page
      .locator('.EditorContainer__lisatiedot .KeyValueRow')
      .filter({ hasText: 'Alkuvaihe' })
    await alkuvaiheRivi.getByRole('button', { name: 'Poista' }).click()
    await alkuvaiheRivi
      .getByRole('button', { name: 'Lisää', exact: true })
      .click()

    await page
      .getByTestId(
        'oo.0.opiskeluoikeus.lisätiedot.alkuvaihe.aikajakso.alku.input'
      )
      .fill('1.9.2024')
    await page
      .getByTestId(
        'oo.0.opiskeluoikeus.lisätiedot.alkuvaihe.aikajakso.loppu.input'
      )
      .fill('31.5.2025')

    await page.getByTestId(saveButton).click()
    await expect(page.getByTestId(editButton)).toBeVisible({ timeout: 15000 })

    await expect(
      page.getByTestId('oo.0.opiskeluoikeus.lisätiedot.alkuvaihe.alku')
    ).toContainText('1.9.2024')
    await expect(
      page.getByTestId('oo.0.opiskeluoikeus.lisätiedot.alkuvaihe.loppu')
    ).toContainText('31.5.2025')
  })

  test('Lisätiedot: oppivelvolliselle ei tarjota alkuvaihetta', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    await fixtures.reset()
    await oppijaPage.goto(url)
    await page.getByTestId(editButton).click()

    const lisätiedot = page.locator('.EditorContainer__lisatiedot')
    await expect(lisätiedot.getByText('Kotiopetusjaksot')).toBeVisible()
    await expect(lisätiedot.getByText('Alkuvaihe')).toHaveCount(0)
  })

  test('Uuden vuosiluokan lisäys esitäyttää luokka-asteen oppiaineet', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    test.setTimeout(60000)
    await fixtures.reset()
    await oppijaPage.goto(url)
    await page.getByTestId(editButton).click()

    // Esimerkkioppija on valmistunut (terminaalitila), jolloin vuosiluokkaa ei
    // voi lisätä. Poistetaan valmistunut-jakso, jolloin lisäys-välilehti tulee
    // näkyviin.
    await page
      .getByTestId('oo.0.opiskeluoikeus.tila.edit.items.1.remove')
      .click()

    // "lisää vuosiluokan suoritus" on viimeinen välilehti (Avgångsbetyg=0,
    // 9. vuosiluokka=1, 8. vuosiluokka=2, lisäys=3).
    await page.getByTestId('oo.0.suoritusTabs.3.tab').click()

    // Luokka-aste on oletuksena 1. vuosiluokka; täytetään luokka ja
    // alkamispäivä (toimipiste peritään viimeisimmästä suorituksesta).
    await page
      .getByTestId('oo.0.modal.uusiVuosiluokanSuoritus.luokka.input')
      .fill('1A')
    await page
      .getByTestId('oo.0.modal.uusiVuosiluokanSuoritus.alkamispäivä.edit.input')
      .fill('15.8.2016')
    await page.getByTestId('oo.0.modal.uusiVuosiluokanSuoritus.submit').click()

    // Uusi 1. vuosiluokka lajitellaan viimeiseksi (indeksi 3) ja modaalissa
    // syötetty alkamispäivä näkyy sen kentässä.
    await expect(
      page.getByTestId('oo.0.suoritukset.3.alkamispäivä.edit.edit.input')
    ).toHaveValue('15.8.2016')

    // Oppiaineet on esitäytetty 1.–2. luokan mallilla (8 ainetta), arvosanoja
    // ei vielä ole.
    await expect(
      page.getByTestId('oo.0.suoritukset.3.osasuoritukset.0.nimi')
    ).toContainText('Ruotsi')
    await expect(
      page.locator(
        '[data-testid^="oo.0.suoritukset.3.osasuoritukset."][data-testid$=".nimi"]'
      )
    ).toHaveCount(8)
  })

  test('Uuden vuosiluokan voi lisätä toiminta-alueittain', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    test.setTimeout(60000)
    await fixtures.reset()
    await oppijaPage.goto(url)
    await page.getByTestId(editButton).click()

    // Valmistunut-jakso estää vuosiluokan lisäyksen, ks. edellinen testi.
    await page
      .getByTestId('oo.0.opiskeluoikeus.tila.edit.items.1.remove')
      .click()

    await lisääVuosiluokka(page, '1', '1A', '15.8.2017', {
      vaihdaKirjaustapa: true
    })

    const rivit = page.locator(
      '[data-testid^="oo.0.suoritukset.3.osasuoritukset."][data-testid$=".nimi"]'
    )
    await expect(rivit).toHaveCount(5)
    await expect(rivit.first()).toHaveText('motoriset taidot')
    await expect(page.locator('.oppiaineet > h5')).toHaveText(
      'Toiminta-alueiden arvosanat'
    )
    // Kirjaustapaa ei voi vaihtaa, kun listalla on jo osasuorituksia.
    await expect(
      page.getByTestId('oo.0.suoritukset.3.kirjaustapa')
    ).toHaveCount(0)

    await page.getByTestId(saveButton).click()
    await expect(page.getByTestId(editButton)).toBeVisible()
    await page.reload()
    await page.getByTestId('oo.0.suoritusTabs.3.tab').click()
    await expect(rivit).toHaveCount(5)
  })

  test('Tyhjällä vuosiluokalla kirjaustavan voi vaihtaa toiminta-alueittaiseksi', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    test.setTimeout(60000)
    await fixtures.reset()
    await oppijaPage.goto(url)
    await page.getByTestId(editButton).click()

    // 9. vuosiluokka on tyhjä, ja oppiaineet näytetään vain luokalle jäävälle.
    await page.getByTestId(ysiluokkaTab).click()
    await page.getByTestId('oo.0.suoritukset.1.jääLuokalle.edit.input').click()

    const kirjaustapa = page.getByTestId('oo.0.suoritukset.1.kirjaustapa.input')
    await expect(kirjaustapa).not.toBeChecked()
    await kirjaustapa.click()

    await expect(page.locator('.oppiaineet > h5')).toHaveText(
      'Toiminta-alueiden arvosanat'
    )
    await expect(page.getByTestId('oppiaineet-pakolliset')).toHaveCount(0)

    await page.getByTestId('oo.0.suoritukset.1.uusi-oppiaine.input').click()
    await page
      .locator('.Select__optionLabel')
      .filter({ hasText: /motoriset taidot/i })
      .click()
    await expect(
      page.getByTestId('oo.0.suoritukset.1.osasuoritukset.0.nimi')
    ).toHaveText('motoriset taidot')

    // Lista ei ole enää tyhjä, joten valinta katoaa ja lisäyspudotus tarjoaa
    // yhä vain toiminta-alueita.
    await expect(kirjaustapa).toHaveCount(0)
    await expect(page.locator('.oppiaineet > h5')).toHaveText(
      'Toiminta-alueiden arvosanat'
    )
  })

  test('Toimipistevalikko merkitsee lakkautetut organisaatiot', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    test.setTimeout(60000)
    await fixtures.reset()
    await oppijaPage.goto(url)
    await page.getByTestId(editButton).click()

    // Valmistunut-jakso estää vuosiluokan lisäyksen, ks. edellinen testi.
    await page
      .getByTestId('oo.0.opiskeluoikeus.tila.edit.items.1.remove')
      .click()
    await page.getByTestId('oo.0.suoritusTabs.3.tab').click()

    const toimipisteInput = page.getByTestId(
      'oo.0.modal.uusiVuosiluokanSuoritus.toimipiste.input'
    )
    const options = page.getByTestId(
      'oo.0.modal.uusiVuosiluokanSuoritus.toimipiste.options'
    )

    // Aapajoen koulu on mockdatassa lakkautettu
    await toimipisteInput.fill('Aapajoen koulu')
    await expect(
      options.locator('.LakkautettuOrganisaatio', {
        hasText: 'Aapajoen koulu (lakkautettu)'
      })
    ).toBeVisible()

    // Aktiivista organisaatiota ei merkitä
    await toimipisteInput.fill('Jyväskylän normaalikoulu')
    await expect(
      options.getByText('Jyväskylän normaalikoulu', { exact: true })
    ).toBeVisible()
    await expect(options.locator('.LakkautettuOrganisaatio')).toHaveCount(0)
  })

  test('Peräkkäin lisättyjen vuosiluokkien alkamispäivä näkyy kentässä', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    // Peräkkäiset lisäykset osuvat samaan välilehti-indeksiin, jolloin
    // EditorContainerin `key={suoritusIndex}` ei pakota uudelleenrenderöintiä
    // ja alkamispäiväkenttä on jo olemassa. Kenttä oli hallitsematon
    // (defaultValue), joten siihen jäi edellisen vuosiluokan päivä.
    test.setTimeout(60000)
    await fixtures.reset()
    await oppijaPage.goto(url)
    await page.getByTestId(editButton).click()

    // Esimerkkioppija on valmistunut (terminaalitila), jolloin vuosiluokkaa ei
    // voi lisätä. Poistetaan valmistunut-jakso, jolloin lisäys tulee mahdolliseksi.
    await page
      .getByTestId('oo.0.opiskeluoikeus.tila.edit.items.1.remove')
      .click()

    // Vuosiluokat lajitellaan laskevasti, joten uusin osuu aina indeksiin 3:
    // ensin 1. vuosiluokka, ja toisen lisäyksen jälkeen 2. vuosiluokka, jolloin
    // 1. siirtyy indeksiin 4. Juuri tästä kenttä saa uuden arvon kiinnittymättä
    // uudelleen.
    await lisääVuosiluokka(page, '1', '1A', '15.8.2016')
    await expect(
      page.getByTestId('oo.0.suoritukset.3.alkamispäivä.edit.edit.input')
    ).toHaveValue('15.8.2016')

    await lisääVuosiluokka(page, '2', '2A', '15.8.2017')
    await expect(
      page.getByTestId('oo.0.suoritukset.3.luokka.edit.input')
    ).toHaveValue('2A')
    await expect(
      page.getByTestId('oo.0.suoritukset.3.alkamispäivä.edit.edit.input')
    ).toHaveValue('15.8.2017')
  })

  test('Tyhjän vuosiluokan muokkauksessa näytetään sekä pakolliset että valinnaiset oppiaineet', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    test.setTimeout(60000)
    await fixtures.reset()
    await oppijaPage.goto(url)
    await page.getByTestId(editButton).click()

    // 9. vuosiluokka on tyhjä. Merkitään oppilas jäämään luokalle, jolloin
    // (tyhjän) vuosiluokan oppiaineet tulevat näkyviin.
    await page.getByTestId(ysiluokkaTab).click()
    await page.getByTestId('oo.0.suoritukset.1.jääLuokalle.edit.input').click()

    // Tyhjällekin vuosiluokalle näytetään molemmat ryhmät, jotta sekä pakollisen
    // että valinnaisen oppiaineen lisäys on mahdollista (ei vain valinnaisen).
    await expect(page.getByTestId('oppiaineet-pakolliset')).toBeVisible()
    await expect(page.getByTestId('oppiaineet-valinnaiset')).toBeVisible()
  })

  test('Arvioimaton oppiaine vahvistetulla suorituksella estää tallennuksen ja merkitään virheelliseksi', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    await fixtures.reset()
    await oppijaPage.goto(url)
    // 8. vuosiluokan läsårsbetyg on vahvistettu, joten palvelin hylkää
    // tallennuksen jos jokin oppiaine jää arvioimatta
    // (KoskiValidator.validateValmiinSuorituksenStatus). Virhe näytetään jo
    // ennen tallennusyritystä suoraan puuttuvan arvosanan kohdalla.
    await page.getByTestId(vuosiluokkaTab).click()
    await page.getByTestId(editButton).click()
    await expect(page.locator('[data-testid$=".errors"]')).toHaveCount(0)

    await page.getByPlaceholder('Lisää pakollinen oppiaine').click()
    await page
      .locator('.Select__optionLabel')
      .filter({ hasText: /^Käsityö$/ })
      .first()
      .click()

    const virheet = page.locator('[data-testid$=".errors"]')
    await expect(virheet).toHaveCount(1)
    await expect(virheet.first()).toHaveAttribute(
      'data-testid',
      /^oo\.0\.suoritukset\.2\.osasuoritukset\.\d+\.errors$/
    )
    await expect(page.getByTestId(saveButton)).toBeDisabled()

    // Arvosanan antaminen poistaa virheen ja sallii tallennuksen.
    const osasuoritus = (await virheet
      .first()
      .getAttribute('data-testid'))!.replace(/\.errors$/, '')
    await page.getByTestId(`${osasuoritus}.arvosana.edit.input`).click()
    await page
      .locator('.Select__optionLabel')
      .filter({ hasText: /^8$/ })
      .first()
      .click()
    await expect(virheet).toHaveCount(0)
    await expect(page.getByTestId(saveButton)).toBeEnabled()
  })

  test('Mukautettu oppimäärä näkyy katselutilassa vain alaviitteenä', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    test.setTimeout(60000)
    await fixtures.reset()
    await oppijaPage.goto(url)
    await page.getByTestId(vuosiluokkaTab).click()
    await page.getByTestId(editButton).click()

    // Ruotsi (osasuoritukset.0) merkitään mukautetuksi. Suorituskieli annetaan,
    // jotta rivi on laajennettavissa myös katselutilassa.
    await page.getByTestId('oo.0.suoritukset.2.osasuoritukset.0.expand').click()
    await page
      .getByTestId(
        'oo.0.suoritukset.2.osasuoritukset.0.properties.mukautettuOppimäärä.edit.input'
      )
      .check()
    // Merkintä näkyy jo muokkaustilassa, jottei se jää virkailijalta
    // huomaamatta suljetulla rivillä
    await expect(
      page.getByTestId('oo.0.suoritukset.2.osasuoritukset.0.footnote')
    ).toHaveText('*')
    const suorituskieliInput = page
      .locator('.OsasuoritusProperty')
      .filter({
        has: page.locator('.OsasuoritusPropertyLabel', {
          hasText: /^Suorituskieli$/
        })
      })
      .locator('input')
    await suorituskieliInput.click()
    await suorituskieliInput.fill('ruotsi')
    await page
      .locator('.Select__optionLabel')
      .filter({ hasText: /^ruotsi$/ })
      .first()
      .click()

    await page.getByTestId(saveButton).click()
    await expect(page.getByTestId(editButton)).toBeVisible({ timeout: 15000 })

    // Sivu ladataan uudelleen, jotta rivi on varmasti suljettu ennen avaamista.
    await oppijaPage.goto(url)
    await page.getByTestId(vuosiluokkaTab).click()
    await expect(
      page.getByTestId('oo.0.suoritukset.2.osasuoritukset.0.footnote')
    ).toHaveText('*')
    await page.getByTestId('oo.0.suoritukset.2.osasuoritukset.0.expand').click()
    const kentät = page.locator('.OsasuoritusPropertyLabel')
    await expect(kentät.filter({ hasText: /^Suorituskieli$/ })).toBeVisible()
    await expect(
      kentät.filter({ hasText: /^Mukautettu oppimäärä$/ })
    ).toHaveCount(0)
  })
})

test.describe('Ahvenanmaan perusopetuksen käyttöliittymä ruotsiksi', () => {
  test.use({ storageState: virkailija('ruotsinkielinen') })

  test('Koulutuksen nimi on Ahvenanmaan termi eikä koulutuskoodin nimi', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    await fixtures.reset()
    await oppijaPage.goto(url)

    await expect(page.getByTestId('oo.0.opiskeluoikeus.nimi')).toContainText(
      'grundskoleutbildning'
    )
    await page.getByTestId(avgångsbetygTab).click()
    await expect(page.getByTestId('oo.0.suoritukset.0.koulutus')).toHaveText(
      'Grundskoleutbildning'
    )
  })

  test('Opiskelijalistalla koulutuksen nimi on Ahvenanmaan termi', async ({
    page,
    fixtures
  }) => {
    await fixtures.reset()
    // Perustiedot-indeksissä on koulutuskoodin nimi, joten tutkintohaku
    // löytää rivit sillä, vaikka listalla näkyy Ahvenanmaan termi.
    await page.goto(
      '/koski/virkailija?nimihaku=Åländsk&tutkintohaku=grundläggande'
    )

    const taulukko = page.getByTestId('oppijataulukko')
    for (const nimi of ['Åländsk, Alina', 'Åländsk, Anders']) {
      await expect(
        taulukko
          .locator('tbody tr')
          .filter({ hasText: nimi })
          .locator('td.tutkinto')
      ).toContainText('Grundskoleutbildning')
    }
    await expect(taulukko.locator('tbody')).not.toContainText(
      'Grundläggande utbildning'
    )
  })

  test('Opiskeluoikeuksien navigaatio nimeää opiskeluoikeuden oppimäärästä', async ({
    oppijaPage,
    fixtures
  }) => {
    await fixtures.reset()
    await oppijaPage.goto(url)

    await expect(
      oppijaPage.opiskeluoikeudetNavValittuVälilehti.locator('.koulutus')
    ).toHaveText('Grundskolans lärokurs på Åland')
  })
})

/** Avaa vuosiluokan lisäysdialogin, täyttää kentät ja klikkaa Lisää. */
async function lisääVuosiluokka(
  page: import('@playwright/test').Page,
  luokkaAste: string,
  luokka: string,
  alkamispäivä: string,
  { vaihdaKirjaustapa = false } = {}
) {
  await page
    .getByRole('button', { name: /lisää vuosiluokan suoritus/i })
    .click()

  const modal = page.locator('.Modal')
  await expect(modal).toBeVisible()

  const tunnisteInput = page.getByTestId(
    'oo.0.modal.uusiVuosiluokanSuoritus.tunniste.input'
  )
  if (!(await tunnisteInput.inputValue()).startsWith(`${luokkaAste}.`)) {
    await tunnisteInput.click()
    await modal
      .locator('.Select__optionLabel')
      .filter({ hasText: new RegExp(`^${luokkaAste}\\. vuosiluokka`) })
      .first()
      .click()
  }

  await page
    .getByTestId('oo.0.modal.uusiVuosiluokanSuoritus.luokka.input')
    .fill(luokka)
  await page
    .getByTestId('oo.0.modal.uusiVuosiluokanSuoritus.alkamispäivä.edit.input')
    .fill(alkamispäivä)
  await page
    .getByTestId('oo.0.modal.uusiVuosiluokanSuoritus.alkamispäivä.edit.input')
    .blur()
  if (vaihdaKirjaustapa) {
    await page
      .getByTestId('oo.0.modal.uusiVuosiluokanSuoritus.kirjaustapa.input')
      .click()
  }

  await page.getByTestId('oo.0.modal.uusiVuosiluokanSuoritus.submit').click()
  await expect(modal).not.toBeVisible()
}

test.describe('Ahvenanmaan perusopetus kansalaiselle', () => {
  test.use({ storageState: kansalainen('150510A0873') })

  test.beforeEach(async ({ fixtures }) => {
    await fixtures.apiLoginAsUser('kalle', 'kalle')
    await fixtures.reset()
    await fixtures.apiLogout()
  })

  test('Koulutuksen koodiarvoa ei näytetä', async ({
    page,
    kansalainenPage
  }) => {
    await kansalainenPage.goto()
    await kansalainenPage.openOpiskeluoikeusByIndex(0)
    await page.getByTestId(avgångsbetygTab).click()
    await expect(page.getByTestId('oo.0.suoritukset.0.koulutus')).toHaveText(
      'Perusopetus'
    )
    await expect(
      page.getByTestId('oo.0.suoritukset.0.koulutuskoodi')
    ).toHaveCount(0)
  })

  test('Suoritusjaossa oppimäärän nimi on Päättötodistus', async ({
    kansalainenPage
  }) => {
    await kansalainenPage.goto()
    await kansalainenPage.openJaaSuoritustietoja()
    await expect(
      kansalainenPage.suoritustietoLabel(
        övernäsSkola,
        'ahvenanmaanperusopetuksenoppimaara',
        '201101'
      )
    ).toHaveText('Päättötodistus')
  })

  test.describe('Muu kuin oppivelvollinen', () => {
    test.use({ storageState: kansalainen('150488-2002') })

    test('Suoritusjaossa oppimäärän nimi on Päättötodistus', async ({
      kansalainenPage
    }) => {
      await kansalainenPage.goto()
      await kansalainenPage.openJaaSuoritustietoja()
      await expect(
        kansalainenPage.suoritustietoLabel(
          övernäsSkola,
          'ahvenanmaanperusopetuksenoppimaaraaikuiset',
          '201101'
        )
      ).toHaveText('Päättötodistus')
    })
  })
})
