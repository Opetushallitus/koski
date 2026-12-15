import { IBExaminationSession } from './IBExaminationSession'
import { IBDiplomanOppiaineenArviointi } from './IBDiplomanOppiaineenArviointi'
import { Koodistokoodiviite } from './Koodistokoodiviite'
import { LocalizedString } from './LocalizedString'
import { IBDiplomanOppiaine } from './IBDiplomanOppiaine'

/**
 * Oppiaine, joka ei kuulu diploman vaatimuksiin eikä vaikuta kokonaispistemäärään
 *
 * @see `fi.oph.koski.schema.IBDiplomanAdditionalSubjectSuoritus`
 */
export type IBDiplomanAdditionalSubjectSuoritus = {
  $class: 'fi.oph.koski.schema.IBDiplomanAdditionalSubjectSuoritus'
  examinationSession: IBExaminationSession
  arviointi?: Array<IBDiplomanOppiaineenArviointi>
  tyyppi: Koodistokoodiviite<
    'suorituksentyyppi',
    'ibdiplomaniboadditionalsubject'
  >
  tila?: Koodistokoodiviite<'suorituksentila', string>
  koulutusmoduuli: IBDiplomanOppiaine
}

export const IBDiplomanAdditionalSubjectSuoritus = (o: {
  examinationSession: IBExaminationSession
  arviointi?: Array<IBDiplomanOppiaineenArviointi>
  tyyppi?: Koodistokoodiviite<
    'suorituksentyyppi',
    'ibdiplomaniboadditionalsubject'
  >
  tila?: Koodistokoodiviite<'suorituksentila', string>
  koulutusmoduuli: IBDiplomanOppiaine
}): IBDiplomanAdditionalSubjectSuoritus => ({
  $class: 'fi.oph.koski.schema.IBDiplomanAdditionalSubjectSuoritus',
  tyyppi: Koodistokoodiviite({
    koodiarvo: 'ibdiplomaniboadditionalsubject',
    koodistoUri: 'suorituksentyyppi'
  }),
  ...o
})

IBDiplomanAdditionalSubjectSuoritus.className =
  'fi.oph.koski.schema.IBDiplomanAdditionalSubjectSuoritus' as const

export const isIBDiplomanAdditionalSubjectSuoritus = (
  a: any
): a is IBDiplomanAdditionalSubjectSuoritus =>
  a?.$class === 'fi.oph.koski.schema.IBDiplomanAdditionalSubjectSuoritus'
