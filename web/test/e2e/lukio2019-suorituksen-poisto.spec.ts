import { expect, test } from './base'
import { virkailija } from './setup/auth'
import { LukioKatselu } from './pages/oppija/components/LukioKatselu'

test.describe('Lukiokoulutus 2019: päätason suorituksen poistaminen', () => {
  test.use({ storageState: virkailija('pää') })

  // Uusilukio, Ulla (250605A518Y)
  const oid = '1.2.246.562.24.00000000015'

  test('Mitätöintilinkkiä ei näytetä, kun opiskeluoikeudella on vain yksi suoritus', async ({
    fixtures,
    page
  }) => {
    await fixtures.reset()
    const katselu = new LukioKatselu(page)
    await katselu.goto(oid)
    await katselu.aloitaMuokkaus()

    await expect(katselu.poistaSuoritusLinkki).toHaveCount(0)
  })
})
