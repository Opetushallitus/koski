import { expect, test } from './base'
import { virkailija } from './setup/auth'
import { LukioKatselu } from './pages/oppija/components/LukioKatselu'

test.describe('Lukiokoulutus 2019: oppiaineen lisäys ja poisto', () => {
  test.use({ storageState: virkailija('pää') })

  // Uusilukio, Ulla (250605A518Y)
  const oid = '1.2.246.562.24.00000000015'
  let katselu: LukioKatselu

  test.beforeEach(async ({ fixtures, page }) => {
    await fixtures.reset()
    katselu = new LukioKatselu(page)
    await katselu.goto(oid)
    await katselu.aloitaMuokkaus()
    await katselu.poistaViimeisinTila()
  })

  test('Valtakunnallisen oppiaineen lisääminen vaatii arvosanan, koska suoritus on valmis', async () => {
    await katselu.lisääOppiaine('Psykologia')

    await expect(katselu.tallennaBtn).toBeDisabled()
    await expect(katselu.arvosanaVaadittuVirhe).toBeVisible()
    await expect(katselu.oppiaineenNimi(katselu.oppiaineRivi('PS'))).toHaveText(
      'Psykologia'
    )
  })

  test('Valtakunnallinen oppiaine voidaan lisätä ja tallentaa arvosanan kanssa', async () => {
    await katselu.lisääOppiaine('Psykologia')
    const ps = katselu.oppiaineRivi('PS')
    await katselu.muokkaaOppiaineenArvosanaa(ps, '9')
    await katselu.tallenna()

    await expect(katselu.oppiaineenNimi(ps)).toHaveText('Psykologia')
    await expect(katselu.oppiaineenArvosana(ps)).toHaveText('9')
  })

  test('Lisätty oppiaine on oletuksena pakollinen, ja valinnaiseksi muuttaminen näkyy nimessä', async () => {
    await katselu.lisääOppiaine('Psykologia')
    const ps = katselu.oppiaineRivi('PS')

    await expect(katselu.pakollinenCheckbox(ps)).toBeChecked()
    await expect(katselu.oppiaineenNimi(ps)).toHaveText('Psykologia')

    await katselu.pakollinenCheckbox(ps).uncheck()
    await expect(katselu.oppiaineenNimi(ps)).toHaveText(
      'Psykologia, valinnainen'
    )
  })

  test('Valtakunnallinen oppiaine voidaan poistaa', async () => {
    await katselu.lisääOppiaine('Psykologia')
    const ps = katselu.oppiaineRivi('PS')
    await katselu.muokkaaOppiaineenArvosanaa(ps, '9')
    await katselu.tallenna()

    await katselu.aloitaMuokkaus()
    await katselu.poistaOppiaine(katselu.oppiaineRivi('PS'))
    await katselu.tallenna()

    await expect(katselu.oppiaineRivi('PS')).toHaveCount(0)
  })
})

test.describe('Lukiokoulutus 2019: vieraan kielen lisääminen', () => {
  test.use({ storageState: virkailija('pää') })

  // Uusilukio, Ulla (250605A518Y)
  const oid = '1.2.246.562.24.00000000015'
  let katselu: LukioKatselu

  test.beforeEach(async ({ fixtures, page }) => {
    await fixtures.reset()
    katselu = new LukioKatselu(page)
    await katselu.goto(oid)
    await katselu.aloitaMuokkaus()
    await katselu.poistaViimeisinTila()
  })

  test('B1-kieli voidaan tallentaa vasta, kun kieli on valittu', async ({
    page
  }) => {
    await katselu.lisääOppiaine('B1-kieli')
    const b1 = katselu.oppiaineRivi('B1')
    await katselu.muokkaaOppiaineenArvosanaa(b1, '9')
    await expect(katselu.tallennaBtn).toBeDisabled()

    await katselu.muokkaaKieliaineenKieltä(b1, 'ruotsi')
    await katselu.tallenna()

    await page.reload()
    await expect(katselu.oppiaineenNimi(b1)).toHaveText('B1-kieli, ruotsi')
    await expect(katselu.oppiaineenArvosana(b1)).toHaveText('9')
  })

  test('Toinen A-kieli voidaan lisätä olemassa olevan rinnalle', async ({
    page
  }) => {
    await katselu.lisääOppiaine('A-kieli')
    const aKielet = katselu.oppiaineRivi('A')
    await expect(aKielet).toHaveCount(2)
    await katselu.muokkaaKieliaineenKieltä(aKielet.last(), 'ranska')
    await katselu.muokkaaOppiaineenArvosanaa(aKielet.last(), '8')
    await katselu.tallenna()

    await page.reload()
    await expect(katselu.oppiaineenNimi(aKielet)).toHaveText([
      'A-kieli, espanja',
      'A-kieli, ranska'
    ])
  })
})

test.describe('Lukiokoulutus 2019: matematiikan oppimäärän valinta uutta oppiainetta lisättäessä', () => {
  test.use({ storageState: virkailija('pää') })

  // Uusilukio, Ulla (250605A518Y)
  const oid = '1.2.246.562.24.00000000015'
  let katselu: LukioKatselu

  test.beforeEach(async ({ fixtures, page }) => {
    await fixtures.reset()
    katselu = new LukioKatselu(page)
    await katselu.goto(oid)
    await katselu.aloitaMuokkaus()
    await katselu.poistaViimeisinTila()
    // Kiinteä fixture sisältää matematiikan jo valmiiksi - poistetaan, jotta
    // "Lisää oppiaine" tarjoaa sen taas.
    await katselu.poistaOppiaine(katselu.oppiaineRivi('MA'))
  })

  test('Matematiikkaa ei lisätä ennen oppimäärän valintaa, ja lisätty oppiaine näyttää valitun oppimäärän', async ({
    page
  }) => {
    await katselu.lisääOppiaine('Matematiikka')

    await expect(katselu.oppiaineRivi('MA')).toHaveCount(0)
    await expect(katselu.matematiikanOppimääräToggle).toBeVisible()

    await katselu.valitseMatematiikanOppimäärä('Matematiikka, pitkä oppimäärä')

    const ma = katselu.oppiaineRivi('MA')
    // Oppimäärä näkyy nimen tilalla muokattavana pudotusvalikkona
    // muokkaustilassa (sama tapa kuin kieliaineen kieli), joten arvo luetaan
    // Select-kentän inputista, ei pelkkänä tekstinä.
    await expect(
      katselu.oppiaineenNimi(ma).locator('.Select__input')
    ).toHaveValue('Matematiikka, pitkä oppimäärä')
    await expect(katselu.matematiikanOppimääräToggle).toHaveCount(0)

    await katselu.muokkaaOppiaineenArvosanaa(ma, '9')
    await katselu.tallenna()

    await expect(katselu.oppiaineenNimi(ma)).toHaveText(
      'Matematiikka, pitkä oppimäärä'
    )
    await expect(katselu.oppiaineenArvosana(ma)).toHaveText('9')

    // Varmistetaan, että tieto on myös todella tallentunut taustajärjestelmään
    await page.reload()
    const maAfterReload = katselu.oppiaineRivi('MA')
    await expect(katselu.oppiaineenNimi(maAfterReload)).toHaveText(
      'Matematiikka, pitkä oppimäärä'
    )
    await expect(katselu.oppiaineenArvosana(maAfterReload)).toHaveText('9')
  })
})
