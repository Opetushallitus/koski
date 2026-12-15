import { describe, expect, it } from 'vitest'

import { järjestäOppiaineet } from '../../app/ib-diploma/ibDiploma'
import {
  IBDiplomanKieliOppiaine,
  isIBDiplomanKieliOppiaine
} from '../../app/types/fi/oph/koski/schema/IBDiplomanKieliOppiaine'
import { IBDiplomanMuuOppiaine } from '../../app/types/fi/oph/koski/schema/IBDiplomanMuuOppiaine'
import { IBDiplomanOppiaine } from '../../app/types/fi/oph/koski/schema/IBDiplomanOppiaine'
import { IBExaminationSession } from '../../app/types/fi/oph/koski/schema/IBExaminationSession'
import { Koodistokoodiviite } from '../../app/types/fi/oph/koski/schema/Koodistokoodiviite'

const taso = (koodiarvo?: string) =>
  koodiarvo === undefined
    ? undefined
    : Koodistokoodiviite({ koodiarvo, koodistoUri: 'oppiaineentasoib' })

const muuOppiaine = (
  koodiarvo: IBDiplomanMuuOppiaine['tunniste']['koodiarvo'],
  tasonKoodi?: string
): IBDiplomanOppiaine =>
  IBDiplomanMuuOppiaine({
    tunniste: Koodistokoodiviite({ koodiarvo, koodistoUri: 'oppiaineetib' }),
    taso: taso(tasonKoodi)
  })

const kieliOppiaine = (
  koodiarvo: IBDiplomanKieliOppiaine['tunniste']['koodiarvo'],
  kieli: string,
  tasonKoodi: string
): IBDiplomanOppiaine =>
  IBDiplomanKieliOppiaine({
    tunniste: Koodistokoodiviite({ koodiarvo, koodistoUri: 'oppiaineetib' }),
    taso: taso(tasonKoodi),
    kieli: Koodistokoodiviite({
      koodiarvo: kieli,
      koodistoUri: 'kielivalikoima'
    })
  })

const suoritus = (
  koulutusmoduuli: IBDiplomanOppiaine,
  year = 2016,
  month = 5
) => ({
  koulutusmoduuli,
  examinationSession: IBExaminationSession({ year, month })
})

const järjestä = (suoritukset: Array<ReturnType<typeof suoritus>>) =>
  järjestäOppiaineet(suoritukset).map(({ koulutusmoduuli }) =>
    isIBDiplomanKieliOppiaine(koulutusmoduuli)
      ? `${koulutusmoduuli.tunniste.koodiarvo} ${koulutusmoduuli.kieli.koodiarvo}`
      : koulutusmoduuli.tunniste.koodiarvo
  )

describe('IB Diploman (IBO) oppiaineiden järjestys', () => {
  it('järjestää uusimman tutkintokerran ensin tasosta ja koodista riippumatta', () => {
    expect(
      järjestä([
        suoritus(muuOppiaine('BIO', 'HL'), 2015, 5),
        suoritus(muuOppiaine('CHE', 'SL'), 2016, 5),
        suoritus(muuOppiaine('PHY', 'SL'), 2016, 11)
      ])
    ).toStrictEqual(['PHY', 'CHE', 'BIO'])
  })

  it('järjestää saman tutkintokerran HL-oppiaineet ennen SL-oppiaineita ja tasottomat viimeiseksi', () => {
    expect(
      järjestä([
        suoritus(muuOppiaine('BIO', 'SL')),
        suoritus(muuOppiaine('CHE')),
        suoritus(muuOppiaine('PHY', 'HL'))
      ])
    ).toStrictEqual(['PHY', 'BIO', 'CHE'])
  })

  it('järjestää saman tason oppiaineet koodin ja kieliaineet sen jälkeen kielen koodin mukaan', () => {
    expect(
      järjestä([
        suoritus(muuOppiaine('HIS', 'HL')),
        suoritus(kieliOppiaine('B', 'SV', 'HL')),
        suoritus(kieliOppiaine('A', 'FI', 'HL')),
        suoritus(kieliOppiaine('B', 'EN', 'HL'))
      ])
    ).toStrictEqual(['A FI', 'B EN', 'B SV', 'HIS'])
  })
})
