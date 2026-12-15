import * as A from 'fp-ts/Array'
import { pipe } from 'fp-ts/lib/function'
import * as number from 'fp-ts/number'
import * as Ord from 'fp-ts/Ord'
import * as string from 'fp-ts/string'
import { t } from '../i18n/i18n'
import { isIBDiplomanKieliOppiaine } from '../types/fi/oph/koski/schema/IBDiplomanKieliOppiaine'
import { IBDiplomanOppiaine } from '../types/fi/oph/koski/schema/IBDiplomanOppiaine'
import { IBExaminationSession } from '../types/fi/oph/koski/schema/IBExaminationSession'

const kuukaudet = [
  'Tammikuu',
  'Helmikuu',
  'Maaliskuu',
  'Huhtikuu',
  'Toukokuu',
  'Kesäkuu',
  'Heinäkuu',
  'Elokuu',
  'Syyskuu',
  'Lokakuu',
  'Marraskuu',
  'Joulukuu'
]

export const formatExaminationSession = (
  session: IBExaminationSession
): string => `${t(kuukaudet[session.month - 1])} ${session.year}`

export const oppiaineenNimi = (oppiaine: IBDiplomanOppiaine): string =>
  isIBDiplomanKieliOppiaine(oppiaine)
    ? `${t(oppiaine.tunniste.nimi)}, ${t(oppiaine.kieli.nimi)}`
    : t(oppiaine.tunniste.nimi)

type JärjestettäväOppiaine = {
  examinationSession: IBExaminationSession
  koulutusmoduuli: IBDiplomanOppiaine
}

const tasojenJärjestys = ['HL', 'SL']

const uusinTutkintokertaEnsin: Ord.Ord<JärjestettäväOppiaine> = pipe(
  number.Ord,
  Ord.contramap(
    (s: JärjestettäväOppiaine) =>
      s.examinationSession.year * 100 + s.examinationSession.month
  ),
  Ord.reverse
)

const tasonMukaan: Ord.Ord<JärjestettäväOppiaine> = pipe(
  number.Ord,
  Ord.contramap((s: JärjestettäväOppiaine) => {
    const indeksi = tasojenJärjestys.indexOf(
      s.koulutusmoduuli.taso?.koodiarvo ?? ''
    )
    return indeksi === -1 ? tasojenJärjestys.length : indeksi
  })
)

const oppiaineenKoodinMukaan: Ord.Ord<JärjestettäväOppiaine> = pipe(
  string.Ord,
  Ord.contramap(
    (s: JärjestettäväOppiaine) => s.koulutusmoduuli.tunniste.koodiarvo
  )
)

const kielenKoodinMukaan: Ord.Ord<JärjestettäväOppiaine> = pipe(
  string.Ord,
  Ord.contramap((s: JärjestettäväOppiaine) =>
    isIBDiplomanKieliOppiaine(s.koulutusmoduuli)
      ? s.koulutusmoduuli.kieli.koodiarvo
      : ''
  )
)

export const järjestäOppiaineet = A.sortBy([
  uusinTutkintokertaEnsin,
  tasonMukaan,
  oppiaineenKoodinMukaan,
  kielenKoodinMukaan
])
