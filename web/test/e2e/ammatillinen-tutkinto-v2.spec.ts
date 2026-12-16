import { expect, test } from './base'
import { getVirkailijaSession, kansalainen, virkailija } from './setup/auth'
import { KoskiFixtures } from './fixtures/KoskiFixtures'
import { Page } from '@playwright/test'

// Luonto- ja ympäristöalan perustutkinto, ops, valmis
const ammattilainen = '1.2.246.562.24.00000000020'
// Luonto- ja ympäristöalan perustutkinto, ops, kesken
const amis = '1.2.246.562.24.00000000026'
// Näyttötutkintoon valmistava koulutus + Autoalan työnjohdon erikoisammattitutkinto
const erikoinen = '1.2.246.562.24.00000000053'
// Automekaanikon erikoisammattitutkinto, reformi, kesken (peruste ilman ryhmiä)
const reformi = '1.2.246.562.24.00000000054'
// Autoalan perustutkinto, näyttö, kesken
const tunnustettu = '1.2.246.562.24.00000000057'
// Ajoneuvoalan perustutkinto, reformi, kesken
const autonen = '1.2.246.562.24.00000000137'
// Kaksi opiskeluoikeutta, joista jälkimmäisessä pelkkä näyttötutkintoon valmistava koulutus
const paallekkaisia = '1.2.246.562.24.00000000104'

// Omnian ostettu autoalan perustutkinto
const ostettu = '1.2.246.562.24.00000000003'
// Tieto- ja viestintätekniikan perustutkinto, organisaatiohistoria
const historoitsija = '1.2.246.562.24.00000000073'

// Puuteollisuuden perustutkinto, perusteella useita koulutuskoodeja
const montaKoulutuskoodia = '1.2.246.562.24.00000000074'
// Tieto- ja viestintätekniikan perustutkinto, koodi poistunut ePerusteista
const poistunutKoulutuskoodi = '1.2.246.562.24.00000000075'

const hojksOpetusryhmä = 'oo.0.opiskeluoikeus.lisätiedot.opetusryhmä'
const hojksOpetusryhmäInput = `${hojksOpetusryhmä}.input`

const suoritus = (page: Page, testId: string) =>
  page.getByTestId(`oo.0.suoritukset.0.${testId}`)

const osanNimi = (page: Page, nimi: string) =>
  page.locator('.OsasuoritusRow__cellContent').getByText(nimi, { exact: true })

test.describe('Ammatillisen tutkinnon uusi käyttöliittymä', () => {
  test.use({ storageState: virkailija('kalle') })

  test.beforeEach(async ({ fixtures }) => {
    await fixtures.reset()
  })

  test.describe('Katselu', () => {
    test('Näyttää perustutkinnon tiedot, tutkinnon osat ja ryhmien laajuudet', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(ammattilainen)

      await expect(page.getByTestId('oo.0.opiskeluoikeus.nimi')).toContainText(
        'Stadin ammatti- ja aikuisopisto, luonto- ja ympäristöalan perustutkinto'
      )
      await expect(page.getByTestId('oo.0.suoritusTabs.0.tab')).toHaveText(
        'Luonto- ja ympäristöalan perustutkinto'
      )
      await expect(suoritus(page, 'koulutus')).toHaveText(
        'Luonto- ja ympäristöalan perustutkinto'
      )
      await expect(suoritus(page, 'peruste.value')).toHaveText('62/011/2014')
      await expect(suoritus(page, 'suoritustapa')).toHaveText(
        'Ammatillinen perustutkinto'
      )
      await expect(suoritus(page, '0.osaamisala')).toHaveText(
        'Ympäristöalan osaamisala'
      )
      await expect(suoritus(page, 'suorituskieli.value')).toHaveText('suomi')
      await expect(suoritus(page, 'painotettu-keskiarvo.value')).toHaveText(
        '4,00'
      )
      await expect(
        suoritus(page, 'suorituksenVahvistus.value.details')
      ).toContainText('Vahvistus: 31.5.2016 Helsinki')
      // Vain tutkinnon osan/osien suorituksella olevia kenttiä ei näytetä
      await expect(page.getByText('Toinen tutkintonimike')).toHaveCount(0)

      // Laajuus ryhmittäin: hyväksytysti arvioidut / perusteen vaatimus
      await expect(suoritus(page, 'yhteensa.1')).toHaveText('135 / 135 osp')
      await expect(suoritus(page, 'yhteensa.2')).toHaveText('38 / 35 osp')
      await expect(suoritus(page, 'yhteensa.3')).toHaveText('5 / 10 osp')
      await expect(suoritus(page, 'yhteensa.4')).toHaveText('5 osp')

      await oppijaPageV2.openAllOsasuoritukset()
      await expect(
        suoritus(page, 'osasuoritukset.0.properties.toimipiste')
      ).toHaveText(
        'Stadin ammatti- ja aikuisopisto, Lehtikuusentien toimipaikka'
      )
      await expect(
        suoritus(page, 'osasuoritukset.0.properties.vahvistus')
      ).toHaveText('31.5.2016 Reijo Reksi, rehtori')
      await expect(
        suoritus(page, 'osasuoritukset.0.properties.arviointi.0.arvosana')
      ).toHaveText('3')
    })

    test('Laajennetun rivin kentät ja sisäkkäinen taulukko sisennetään samaan kohtaan rivin nimestä', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(autonen)
      await oppijaPageV2.openAllOsasuoritukset()
      await expect(
        page.locator('.OsasuoritusHeader--sisakkainen').first()
      ).toBeVisible()

      const asettelu = await page.evaluate(() => {
        const vasen = (e: Element | null | undefined) =>
          Math.round(e!.getBoundingClientRect().left)
        const rivit = [...document.querySelectorAll('.OsasuoritusRow')]
        const rivi = (nimi: string) =>
          rivit.find((r) => r.textContent.includes(nimi))!
        // Korkeakouluopinnot-rivin laajennuksessa on vain sisäkkäinen taulukko
        const ylätaso = rivi('Korkeakouluopinnot')
        const sisäkkäinen = rivi('Saksa')
        return {
          rivinNimi: vasen(
            rivit[0].querySelector('.OsasuoritusRow__cellContent')
          ),
          kentänNimi: vasen(
            rivit[0].nextElementSibling!.querySelector(
              '.OsasuoritusPropertyLabel'
            )
          ),
          ylätasonNimi: vasen(
            ylätaso.querySelector('.OsasuoritusRow__cellContent')
          ),
          sisäkkäinenPainike: vasen(
            sisäkkäinen.querySelector('.ExpandButton')
          ),
          // Katselutilassa arvioimattoman osan Arviointi-kenttää ei näytetä
          tyhjätArvioinnit: [
            ...document.querySelectorAll('.OsasuoritusProperty')
          ].filter(
            (kenttä) =>
              kenttä
                .querySelector('.OsasuoritusPropertyLabel')
                ?.textContent.trim() === 'Arviointi' &&
              !kenttä.querySelector('.KeyValueTable')
          ).length
        }
      })

      expect(asettelu.ylätasonNimi).toBe(asettelu.rivinNimi)
      expect(asettelu.kentänNimi).toBeGreaterThan(asettelu.rivinNimi)
      expect(asettelu.sisäkkäinenPainike).toBe(asettelu.kentänNimi)
      expect(asettelu.tyhjätArvioinnit).toBe(0)
    })

    test('Jakson päivämäärät näytetään vain annetuilta osin', async ({
      page,
      oppijaPage
    }) => {
      await oppijaPage.goto(amis)

      // Hojks ja osaamisala ilman päivämääriä: ei irrallisia viivoja
      const hojks = page.getByTestId(
        'oo.0.opiskeluoikeus.lisätiedot.opetusryhmä'
      )
      await expect(hojks.locator('..')).toHaveText('Yleinen opetusryhmä')
      await expect(
        page.getByTestId('oo.0.opiskeluoikeus.lisätiedot.alku')
      ).toHaveCount(0)
      await expect(suoritus(page, '0.osaamisala').locator('..')).toHaveText(
        'Ympäristöalan osaamisala'
      )

      // Avoin jakso näytetään muodossa "alku —"
      await expect(
        page.locator('.KeyValueRow', { hasText: 'Vankilaopetuksessa' })
      ).toHaveText(/Vankilaopetuksessa\s*2\.9\.2013 —\s*$/)
    })

    test('Näyttötutkinnolla ei ole keskiarvoa eikä perusteen ryhmittelyä', async ({
      page,
      oppijaPage
    }) => {
      await oppijaPage.goto(tunnustettu)

      await expect(suoritus(page, 'suoritustapa')).toHaveText('Näyttötutkinto')
      await expect(suoritus(page, 'yhteensa')).toHaveText('15 osp')
      await expect(page.getByText('Painotettu keskiarvo')).toHaveCount(0)

      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await expect(
        suoritus(page, 'painotettu-keskiarvo.edit.input')
      ).toHaveCount(0)
    })

    test('Näyttää näyttötutkintoon valmistavan koulutuksen ja tutkinnon omilla välilehdillään', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(erikoinen)

      await expect(page.getByTestId('oo.0.opiskeluoikeus.nimi')).toContainText(
        'Stadin ammatti- ja aikuisopisto, näyttötutkintoon valmistava koulutus'
      )
      await expect(page.getByTestId('oo.0.suoritusTabs.0.tab')).toHaveText(
        'Näyttötutkintoon valmistava koulutus'
      )
      await expect(page.getByTestId('oo.0.suoritusTabs.1.tab')).toHaveText(
        'Autoalan työnjohdon erikoisammattitutkinto'
      )

      await expect(suoritus(page, 'koulutus')).toHaveText(
        'Näyttötutkintoon valmistava koulutus'
      )
      await expect(suoritus(page, 'tutkinto')).toHaveText(
        'Autoalan työnjohdon erikoisammattitutkinto'
      )
      await expect(suoritus(page, 'peruste.value')).toHaveText('40/011/2001')
      await expect(suoritus(page, 'alkamispäivä.value')).toHaveText('1.9.2012')
      await expect(suoritus(page, 'päättymispäivä.value')).toHaveText(
        '31.5.2015'
      )
      await expect(
        suoritus(page, 'suorituksenVahvistus.value.details')
      ).toContainText('Vahvistus: 31.5.2015 Helsinki')

      await oppijaPageV2.openAllOsasuoritukset()
      await expect(
        suoritus(page, 'osasuoritukset.1.properties.kuvaus.value')
      ).toHaveText('valojärjestelmät')

      await page.getByTestId('oo.0.suoritusTabs.1.tab').click()
      await expect(
        page.getByTestId('oo.0.suoritukset.1.suoritustapa')
      ).toHaveText('Näyttötutkinto')
      await expect(page.getByTestId('oo.0.suoritukset.1.yhteensa')).toHaveText(
        '0 osp'
      )
    })

    test('Näyttää osasuoritusten alkamispäivät ja valmistavan koulutuksen osan suorituskielen', async ({
      page,
      fixtures,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(ammattilainen)
      await oppijaPageV2.openAllOsasuoritukset()
      await expect(
        suoritus(
          page,
          'osasuoritukset.7.properties.osasuoritukset.4.properties.alkamispäivä'
        )
      ).toHaveText('1.1.2014')

      await fixtures.muokkaaOpiskeluoikeutta(erikoinen, (oo) => {
        oo.suoritukset[0].osasuoritukset[1].suorituskieli = {
          koodiarvo: 'SV',
          koodistoUri: 'kieli'
        }
        oo.suoritukset[0].osasuoritukset[1].alkamispäivä = '2014-09-01'
      })
      await oppijaPage.goto(erikoinen)
      await oppijaPageV2.openAllOsasuoritukset()
      await expect(
        suoritus(page, 'osasuoritukset.1.properties.suorituskieli.value')
      ).toHaveText('ruotsi')
      await expect(
        suoritus(page, 'osasuoritukset.1.properties.alkamispäivä')
      ).toHaveText('1.9.2014')
    })
  })

  test.describe('Virkailijalle näytettävät tiedot', () => {
    test('Koulutuksen koodiarvo näytetään', async ({ page, oppijaPage }) => {
      await oppijaPage.goto(ammattilainen)
      await expect(page.locator('.AmmatillinenTutkinto')).toContainText(
        '361902'
      )
    })

    test('Ostettu-tieto näytetään', async ({ page, oppijaPage }) => {
      await oppijaPage.goto(ostettu)
      await expect(page.getByText('Ostettu', { exact: true })).toBeVisible()
    })

    test('Organisaatiohistoria näytetään', async ({ page, oppijaPage }) => {
      await oppijaPage.goto(historoitsija)
      await expect(
        page.getByText('Opiskeluoikeuden organisaatiohistoria')
      ).toBeVisible()
    })
  })

  test.describe('Perusteen linkki', () => {
    const perusteLinkki = (page: Page) =>
      page.locator('.AmmatillinenTutkinto a').first()

    test('Keskeneräisestä opiskeluoikeudesta linkitetään uusimpaan perusteeseen uudessa välilehdessä', async ({
      page,
      oppijaPage
    }) => {
      await oppijaPage.goto(reformi)
      // -1 on testidatassa tarkoituksellinen epävalidi id
      await expect(perusteLinkki(page)).toHaveAttribute('href', /-1/)
      await expect(perusteLinkki(page)).toHaveAttribute('target', '_blank')
    })

    test('Päättyneestä opiskeluoikeudesta linkitetään päättymispäivänä voimassa olleeseen perusteeseen', async ({
      page,
      oppijaPage,
      fixtures
    }) => {
      await fixtures.muokkaaOpiskeluoikeutta(reformi, (oo) => {
        oo.tila.opiskeluoikeusjaksot.push({
          alku: '2018-12-31',
          tila: {
            koodiarvo: 'katsotaaneronneeksi',
            koodistoUri: 'koskiopiskeluoikeudentila'
          }
        })
      })
      await oppijaPage.goto(reformi)
      await expect(perusteLinkki(page)).toHaveAttribute('href', /2434073/)
    })
  })

  test.describe('Muokkaus', () => {
    test('Uuden tilan valinnoissa ei ole eronnut-tilaa', async ({
      page,
      oppijaPage
    }) => {
      await oppijaPage.goto(amis)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await page.getByTestId('oo.0.opiskeluoikeus.tila.edit.add').click()
      const tilat = page.getByTestId(
        'oo.0.opiskeluoikeus.tila.edit.modal.tila.edit'
      )
      await expect(tilat.locator('label')).toHaveText([
        'Katsotaan eronneeksi',
        'Läsnä',
        'Loma',
        'Peruutettu',
        'Väliaikaisesti keskeytynyt',
        'Valmistunut'
      ])
    })

    test('Laajuuteen lasketaan vain hyväksytysti arvioidut tutkinnon osat', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(amis)
      await expect(suoritus(page, 'yhteensa.1')).toHaveText('90 / 135 osp')

      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      // Perusteen mukaan tämän tutkinnon osan laajuus on vähintään 15 osp
      await suoritus(page, 'osasuoritukset.3.laajuus.edit.input').fill('15')
      await expect(suoritus(page, 'yhteensa.1')).toHaveText('90 / 135 osp')

      await suoritus(page, 'osasuoritukset.3.arvosana.input').click()
      await suoritus(
        page,
        'osasuoritukset.3.arvosana.options.Arviointiasteikko ammatillinen T1-K3.arviointiasteikkoammatillinent1k3_2.item'
      ).click()
      await expect(suoritus(page, 'yhteensa.1')).toHaveText('105 / 135 osp')

      await oppijaPageV2.tallenna()
      await expect(suoritus(page, 'yhteensa.1')).toHaveText('105 / 135 osp')
      await expect(suoritus(page, 'osasuoritukset.3.laajuus.value')).toHaveText(
        '15 osp'
      )
    })

    test('Yhteisen tutkinnon osan ja sen osa-alueen lisääminen', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(amis)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()

      await suoritus(page, 'uusi-yhteinen-tutkinnonosa.input').click()
      await suoritus(
        page,
        'uusi-yhteinen-tutkinnonosa.options.101053.item'
      ).click()
      await suoritus(
        page,
        'osasuoritukset.6.properties.uusi-yhteinen-osan-osa-alue.input'
      ).click()
      await suoritus(
        page,
        'osasuoritukset.6.properties.uusi-yhteinen-osan-osa-alue.options.AI.item'
      ).click()
      await suoritus(
        page,
        'osasuoritukset.6.properties.osasuoritukset.0.properties.arviointi.lisää-arviointi'
      ).click()

      await oppijaPageV2.tallenna()
      await expect(
        osanNimi(page, 'Viestintä- ja vuorovaikutusosaaminen')
      ).toBeVisible()
      await expect(suoritus(page, 'yhteensa.2')).toHaveText('0 / 35 osp')
    })

    test('Vapaasti valittavan paikallisen tutkinnon osan lisääminen', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(amis)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()

      // Painikkeet ovat ryhmien järjestyksessä: ammatilliset, vapaasti valittavat, ...
      await page
        .getByRole('button', { name: 'Lisää paikallinen tutkinnon osa' })
        .nth(1)
        .click()
      await page.locator('.Modal input').fill('Hassut temput')
      await page
        .locator('.Modal')
        .getByRole('button', { name: 'Lisää tutkinnon osa' })
        .click()

      await oppijaPageV2.tallenna()
      await expect(osanNimi(page, 'Hassut temput')).toBeVisible()
    })

    test('Tutkinnon osan lisääminen toisesta tutkinnosta', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(amis)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()

      await page
        .getByRole('button', {
          name: 'Lisää tutkinnon osa toisesta tutkinnosta'
        })
        .nth(1)
        .click()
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

      await oppijaPageV2.tallenna()
      await expect(osanNimi(page, 'Ruiskumaalaustyöt')).toBeVisible()
      // Lisätty rivi on edelleen auki
      await expect(
        suoritus(page, 'osasuoritukset.6.properties.tutkintoNimi')
      ).toHaveText('Autoalan perustutkinto')
    })

    test('Tutkinnon osan lisääminen toisesta tutkinnosta, kun tutkinto on suorituksen oma', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(amis)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()

      await page
        .getByRole('button', {
          name: 'Lisää tutkinnon osa toisesta tutkinnosta'
        })
        .nth(1)
        .click()
      await suoritus(page, 'modal.tutkinto.input').fill('luonto')
      await suoritus(
        page,
        'modal.tutkinto.options.361902_62/011/2014.item'
      ).click()
      await suoritus(
        page,
        'modal.uusi-muu-tutkinnonosa-toisesta-tutkinnosta.input'
      ).click()
      await suoritus(
        page,
        'modal.uusi-muu-tutkinnonosa-toisesta-tutkinnosta.options.100431.item'
      ).click()
      await page
        .locator('.Modal')
        .getByRole('button', { name: 'Lisää' })
        .last()
        .click()

      await oppijaPageV2.tallenna()
      await expect(
        osanNimi(page, 'Kestävällä tavalla toimiminen').last()
      ).toBeVisible()
    })

    test('Lukio-opinnon lisääminen pelkällä nimellä, peruste esivalitaan', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(autonen)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await suoritus(page, 'osasuoritukset.4.expand').click()
      await page.getByRole('button', { name: 'Lisää lukio-opinto' }).click()
      await page.locator('.Modal input').first().fill('MAA4 Vektorit')
      await expect(
        page.locator('.Modal [data-testid$="peruste.input"]')
      ).toHaveValue(/^OPH-2263-2019 /)
      await page.locator('.Modal').getByRole('button', { name: 'Lisää' }).click()

      await oppijaPageV2.tallenna()
      await oppijaPageV2.openAllOsasuoritukset()
      await expect(page.getByText('MAA4 Vektorit').first()).toBeVisible()
    })

    test('Hojks tallentuu pelkällä opetusryhmällä', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(autonen)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await page
        .locator('.KeyValueRow', {
          has: page.getByText('Hojks', { exact: true })
        })
        .getByRole('button', { name: 'Lisää' })
        .click()
      await page.getByTestId(hojksOpetusryhmäInput).click()
      await page
        .getByTestId(`${hojksOpetusryhmä}.options.1.item`)
        .click()

      await oppijaPageV2.tallenna()
      await expect(
        page.getByTestId('oo.0.opiskeluoikeus.lisätiedot.opetusryhmä')
      ).toHaveText('Yleinen opetusryhmä')
    })

    test('Poistunut koulutuskoodi päivittyy perusteen ainoaan koulutukseen', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(poistunutKoulutuskoodi)
      const koulutus = page.locator('.AmmatillinenTutkinto')
      await expect(koulutus).toContainText('123456')

      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await expect(koulutus).toContainText('341101')
      await oppijaPageV2.tallenna()
      await expect(koulutus).toContainText('341101')
    })

    test('Koulutuskoodin voi valita, kun perusteella on useita koulutuksia', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(montaKoulutuskoodia)
      const koulutus = page.locator('.AmmatillinenTutkinto')
      await expect(koulutus).toContainText('12345')

      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await suoritus(page, 'koulutuskoodi.input').click()
      for (const koodi of ['12345', '351741', '451741']) {
        await expect(
          suoritus(page, `koulutuskoodi.options.${koodi}.item`)
        ).toBeVisible()
      }
      await suoritus(page, 'koulutuskoodi.options.351741.item').click()

      await oppijaPageV2.tallenna()
      await expect(koulutus).toContainText('351741')
    })

    test('Näytön kuvauksen tyhjentäminen poistaa kuvauksen', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(ammattilainen)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await suoritus(page, 'osasuoritukset.1.expand').click()
      // Tyhjä kuvaus olisi palvelimelle virhe (emptyString), joten
      // tyhjennetty kenttä poistetaan tallennettavasta näytöstä
      await suoritus(
        page,
        'osasuoritukset.1.properties.nayton-kuvaus.input'
      ).clear()
      await oppijaPageV2.tallenna()

      await expect(
        page.getByText('työpaikka: Muksulan päiväkoti, Kaarinan kunta')
      ).toBeVisible()
      await expect(
        page.getByText('Muksulan päiväkodin ympäristövaikutusten', {
          exact: false
        })
      ).toHaveCount(0)
    })

    test('Osaamisen tunnustamisen lisääminen tutkinnon osalle', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(amis)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await suoritus(page, 'osasuoritukset.0.expand').click()
      await suoritus(
        page,
        'osasuoritukset.0.properties.tunnustettu.edit.add'
      ).click()
      await suoritus(
        page,
        'osasuoritukset.0.properties.tunnustettu.edit.selite.input'
      ).fill('Tunnustettu aiemmasta tutkinnosta')

      await oppijaPageV2.tallenna()
      await expect(
        suoritus(page, 'osasuoritukset.0.properties.tunnustettu.selite')
      ).toHaveText('Tunnustettu aiemmasta tutkinnosta')
    })

    test('Keskiarvo tallennetaan ja näytetään kahden desimaalin tarkkuudella', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      // Keskiarvon voi antaa vain valmiille suoritukselle
      await oppijaPage.goto(ammattilainen)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await suoritus(page, 'painotettu-keskiarvo.edit.input').fill('3.5')

      await oppijaPageV2.tallenna()
      await expect(suoritus(page, 'painotettu-keskiarvo.value')).toHaveText(
        '3,50'
      )
    })

    test('Osaamisalaksi tarjotaan perusteen osaamisalat', async ({
      page,
      oppijaPage
    }) => {
      await oppijaPage.goto(amis)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await suoritus(page, '0.osaamisala.input').click()

      const vaihtoehdot = suoritus(page, '0.osaamisala.options').locator(
        '[data-testid$=".item"]'
      )
      await expect(vaihtoehdot).toHaveCount(3)
      expect((await vaihtoehdot.allTextContents()).sort()).toEqual([
        'Luontoalan osaamisala',
        'Porotalouden osaamisala',
        'Ympäristöalan osaamisala'
      ])
    })

    test('Ryhmittelemättömän perusteen tutkinnon osa tallentuu ilman ryhmää', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(reformi)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()

      // Korkeakouluopintoja ja jatko-opintovalmiuksia tukevia opintoja voi
      // lisätä vain ammatillisiin tutkinnon osiin, joita ei tässä perusteessa ole
      await expect(suoritus(page, 'uusi-korkeakouluopinto')).toHaveCount(0)

      await suoritus(page, 'uusi-muu-tutkinnonosa.input').click()
      await suoritus(page, 'uusi-muu-tutkinnonosa.options.300050.item').click()

      // Backend hylkää ryhmän muulle kuin ammatillisen perustutkinnon osalle
      await oppijaPageV2.tallenna()
      await expect(osanNimi(page, 'Ajoneuvoalan kehitystehtävä')).toBeVisible()
    })

    test('Korkeakouluopinnoille ja jatko-opintovalmiuksia tukeville opinnoille ei näytetä tyhjää laajuutta', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(autonen)
      await expect(suoritus(page, 'osasuoritukset.0.laajuus.value')).toHaveText(
        '–'
      )
      await expect(suoritus(page, 'osasuoritukset.3.laajuus.value')).toHaveCount(
        0
      )
      await expect(suoritus(page, 'osasuoritukset.4.laajuus.value')).toHaveCount(
        0
      )

      // Skeema sallii laajuuden, joten tallennettu arvo näytetään
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await suoritus(page, 'osasuoritukset.3.laajuus.edit.input').fill('5')
      await oppijaPageV2.tallenna()
      await expect(suoritus(page, 'osasuoritukset.3.laajuus.value')).toHaveText(
        '5 osp'
      )
    })

    test('Korkeakouluopintokokonaisuuden laajuus lasketaan ammatillisiin tutkinnon osiin', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(autonen)
      await expect(suoritus(page, 'yhteensa.1')).toHaveText('11 / 145 osp')
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()

      await suoritus(page, 'osasuoritukset.3.expand').click()
      await page
        .getByRole('button', { name: 'Lisää korkeakouluopintokokonaisuus' })
        .click()
      await page.locator('.Modal input').fill('Johdatus ohjelmointiin')
      await page
        .locator('.Modal')
        .getByRole('button', { name: 'Lisää' })
        .click()

      const kokonaisuus = 'osasuoritukset.3.properties.osasuoritukset.1'
      await suoritus(page, `${kokonaisuus}.laajuus.edit.input`).fill('5')
      await suoritus(page, `${kokonaisuus}.arvosana.input`).click()
      await page
        .locator(
          `[data-testid^="oo.0.suoritukset.0.${kokonaisuus}.arvosana.options."][data-testid$=".arviointiasteikkoammatillinen15_4.item"]`
        )
        .click()
      await expect(suoritus(page, 'yhteensa.1')).toHaveText('16 / 145 osp')

      await oppijaPageV2.tallenna()
      await expect(suoritus(page, 'yhteensa.1')).toHaveText('16 / 145 osp')
    })

    test('Näyttötutkintoon valmistavan koulutuksen osien lisääminen', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(erikoinen)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()

      await suoritus(page, 'uusi-muu-tutkinnonosa.input').click()
      await suoritus(page, 'uusi-muu-tutkinnonosa.options.104053.item').click()

      await suoritus(page, 'lisaa-paikallinen-osa').click()
      await page.locator('.Modal input').fill('Hassut temput')
      await page
        .locator('.Modal')
        .getByRole('button', { name: 'Lisää tutkinnon osa' })
        .click()

      await suoritus(page, 'lisaa-osa-toisesta-tutkinnosta').click()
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

      await oppijaPageV2.tallenna()
      for (const nimi of [
        'Asiakaspalvelu ja korjaamopalvelujen markkinointi',
        'Hassut temput',
        'Ruiskumaalaustyöt'
      ]) {
        await expect(osanNimi(page, nimi)).toBeVisible()
      }
    })

    test('Näyttötutkintoon valmistavan koulutuksen suorituksen lisääminen ja poistaminen', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(tunnustettu)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()

      await page
        .getByText('lisää näyttötutkintoon valmistavan koulutuksen suoritus')
        .click()
      await expect(page.getByTestId('oo.0.suoritukset.1.tutkinto')).toHaveText(
        'Autoalan perustutkinto'
      )

      await oppijaPageV2.tallenna()
      await expect(page.getByTestId('oo.0.suoritusTabs.1.tab')).toHaveText(
        'Näyttötutkintoon valmistava koulutus'
      )

      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await page.getByTestId('oo.0.suoritusTabs.1.tab').click()
      await page.getByTestId('oo.0.suoritukset.1.button').click()
      await page.getByTestId('oo.0.suoritukset.1.confirm').click()

      // Poisto tallentuu heti kuten tallennus ja päättää muokkaustilan
      await expect(page.getByTestId('oo.0.opiskeluoikeus.edit')).toBeVisible()
      await expect(page.getByTestId('oo.0.suoritusTabs.1.tab')).toHaveCount(0)

      // Muokkauksen peruminen ei palauta poistettua suoritusta
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await page.getByTestId('oo.0.opiskeluoikeus.cancelEdit').click()
      await expect(page.getByTestId('oo.0.suoritusTabs.0.tab')).toHaveText(
        'Autoalan perustutkinto'
      )
      await expect(
        page.getByRole('button', {
          name: 'Näyttötutkintoon valmistava koulutus'
        })
      ).toHaveCount(0)

      await oppijaPage.goto(tunnustettu)
      await expect(page.getByTestId('oo.0.suoritusTabs.0.tab')).toHaveText(
        'Autoalan perustutkinto'
      )
      await expect(page.getByTestId('oo.0.suoritusTabs.1.tab')).toHaveCount(0)
    })

    test('Tallentamattoman päätason suorituksen poisto ei tallenna mitään', async ({
      page,
      oppijaPage,
      oppijaPageV2
    }) => {
      await oppijaPage.goto(tunnustettu)
      await page.getByTestId('oo.0.opiskeluoikeus.edit').click()
      await page
        .getByText('lisää näyttötutkintoon valmistavan koulutuksen suoritus')
        .click()
      await page.getByTestId('oo.0.suoritukset.1.button').click()
      await page.getByTestId('oo.0.suoritukset.1.confirm').click()

      // Suoritusta ei ollut backendillä, joten muokkaustila jatkuu
      await expect(
        page.getByTestId('oo.0.suoritukset.0.suoritustapa')
      ).toHaveText('Näyttötutkinto')
      await expect(
        page.getByRole('button', {
          name: 'Näyttötutkintoon valmistava koulutus'
        })
      ).toHaveCount(0)
      await page.getByTestId('oo.0.opiskeluoikeus.cancelEdit').click()
      await expect(page.getByTestId('oo.0.suoritusTabs.1.tab')).toHaveCount(0)
    })

    test('Ammatillisen tutkinnon suorituksen lisääminen näyttötutkintoon valmistavalle koulutukselle', async ({
      page,
      oppijaPage
    }) => {
      await oppijaPage.goto(paallekkaisia)
      // Oppijalla on kaksi opiskeluoikeutta, joista jälkimmäinen on pelkkä valmistava koulutus
      await page.getByTestId('oo.0.opiskeluoikeus.edit').nth(1).click()
      await page.getByText('lisää ammatillisen tutkinnon suoritus').click()

      await expect(page.getByTestId('oo.0.suoritusTabs.1.tab')).toHaveText(
        'Autoalan työnjohdon erikoisammattitutkinto'
      )
      await expect(
        page.getByTestId('oo.0.suoritukset.1.suoritustapa')
      ).toHaveText('Näyttötutkinto')
    })
  })
})

test.describe('Ammatillisen tutkinnon uusi käyttöliittymä ruotsiksi', () => {
  test.use({ storageState: virkailija('ruotsinkielinen') })

  test('Hyväksytty-arvosana näytetään nimellä ja numeerinen arvosana koodiarvona', async ({
    page,
    oppijaPage,
    fixtures
  }) => {
    await fixtures.reset()
    await oppijaPage.goto(ammattilainen)

    // Vesistöjen kunnostaminen ja hoitaminen, asteikko Hyväksytty/Hylätty
    await expect(suoritus(page, 'osasuoritukset.5.arvosana.value')).toHaveText(
      'Godkänd'
    )
    // T1–K3-asteikon arvosanan nimi olisi "berömlig"
    await expect(suoritus(page, 'osasuoritukset.1.arvosana.value')).toHaveText(
      '3'
    )

    await suoritus(page, 'osasuoritukset.5.expand').click()
    await expect(
      suoritus(page, 'osasuoritukset.5.properties.arviointi.0.arvosana')
    ).toHaveText('Godkänd')
    await expect(
      suoritus(
        page,
        'osasuoritukset.5.properties.osasuoritukset.0.arvosana.value'
      )
    ).toHaveText('Godkänd')
    // Näytön arvosana
    await expect(
      suoritus(page, 'osasuoritukset.5.properties.arvosana')
    ).toHaveText('3')
  })
})

test.describe('Ammatillisen tutkinnon uusi käyttöliittymä kansalaiselle', () => {
  test.beforeAll(async ({ browser }, testInfo) => {
    const virkailijaSessionPath = await getVirkailijaSession(
      testInfo,
      'kalle',
      'kalle'
    )
    const ctx = await browser.newContext({
      storageState: virkailijaSessionPath
    })
    await new KoskiFixtures(await ctx.newPage()).reset()
  })
  test.use({ storageState: kansalainen('280618-402H') })

  test('Näyttää tutkinnon tiedot ja ryhmien laajuudet', async ({
    page,
    kansalainenPage
  }) => {
    await kansalainenPage.goto()
    await page.locator('.OpiskeluoikeusTitle__expand').first().click()

    await expect(suoritus(page, 'koulutus')).toHaveText(
      'Luonto- ja ympäristöalan perustutkinto'
    )
    await expect(suoritus(page, 'yhteensa.1')).toHaveText('135 / 135 osp')
    await expect(page.getByTestId('oo.0.opiskeluoikeus.edit')).toHaveCount(0)
    await expect(page.locator('.AmmatillinenTutkinto')).not.toContainText(
      '361902'
    )
  })

  test.describe('Ostettu koulutus', () => {
    test.use({ storageState: kansalainen('080154-770R') })

    test('Ostettu-tietoa ei näytetä', async ({ page, kansalainenPage }) => {
      await kansalainenPage.goto()
      await page.locator('.OpiskeluoikeusTitle__expand').first().click()
      await expect(suoritus(page, 'koulutus')).toBeVisible()
      await expect(page.getByText('Ostettu')).toHaveCount(0)
    })
  })

  test.describe('Opiskeluoikeus, jolla on organisaatiohistoriaa', () => {
    test.use({ storageState: kansalainen('200994-834A') })

    test('Organisaatiohistoriaa ei näytetä', async ({
      page,
      kansalainenPage
    }) => {
      await kansalainenPage.goto()
      await page.locator('.OpiskeluoikeusTitle__expand').first().click()
      await expect(suoritus(page, 'koulutus')).toBeVisible()
      await expect(
        page.getByText('Opiskeluoikeuden organisaatiohistoria')
      ).toHaveCount(0)
    })
  })

  test('Sivulla ei saavutettavuusvirheitä', async ({
    page,
    kansalainenPage,
    makeAxeBuilder
  }) => {
    await kansalainenPage.goto()
    await page.locator('.OpiskeluoikeusTitle__expand').first().click()
    await expect(suoritus(page, 'koulutus')).toBeVisible()
    const accessibilityScanResults = await makeAxeBuilder().analyze()
    expect(accessibilityScanResults.violations).toEqual([])
  })
})
