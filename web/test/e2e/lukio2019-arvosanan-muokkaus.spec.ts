import { expect, test } from './base'
import { virkailija } from './setup/auth'
import { LukioKatselu } from './pages/oppija/components/LukioKatselu'

test.describe('Lukiokoulutus 2019: arvosanan muokkaus', () => {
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

  test('Oppiaineen arvosana voidaan muuttaa ja tallentaa', async () => {
    const ai = katselu.oppiaineRivi('AI')
    await katselu.muokkaaOppiaineenArvosanaa(ai, '8')
    await katselu.tallenna()

    await expect(katselu.oppiaineenArvosana(ai)).toHaveText('8')
  })

  test('Moduulin arvosanaa voidaan muuttaa', async () => {
    const ma = katselu.oppiaineRivi('MA')
    const mab4 = katselu.kurssi(ma, 'MAB4')
    await katselu.muokkaaKurssinArvosanaa(mab4, '6')
    await katselu.tallenna()

    await expect(katselu.kurssinArvosana(mab4)).toHaveText('6')
  })
})
