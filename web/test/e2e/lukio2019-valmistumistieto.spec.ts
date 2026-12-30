import { expect, test } from './base'
import { virkailija } from './setup/auth'
import { formatFinnishDate } from '../../app/date/date'
import { LukioKatselu } from './pages/oppija/components/LukioKatselu'

test.describe('Lukiokoulutus 2019: valmistumistieto', () => {
  test.use({ storageState: virkailija('pää') })

  // Uusilukionaineopiskelija, Urho (010705A6119) - "lukion aineopinnot",
  // jonka ainoan suorituksen vahvistus puuttuu, ja jonka olemassa oleva
  // "Valmistunut"-tila (2021) poistetaan tässä testissä, ennen kuin uusi
  // lisätään.
  const oid = '1.2.246.562.24.00000000016'

  test('Valmistumistieto voidaan lisätä, vaikka suoritusta ei ole vahvistettu', async ({
    fixtures,
    page
  }) => {
    await fixtures.reset()
    const katselu = new LukioKatselu(page)
    await katselu.goto(oid)
    await katselu.aloitaMuokkaus()
    await katselu.poistaViimeisinTila()

    const tänään = formatFinnishDate(new Date())!

    await katselu.lisääTila('Valmistunut')
    await katselu.tallenna()

    await expect(katselu.opiskeluoikeudenTiedot).toContainText(tänään)
  })
})
