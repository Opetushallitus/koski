import {
  IBDiplomanAdditionalSubjectSuoritus,
  isIBDiplomanAdditionalSubjectSuoritus
} from './IBDiplomanAdditionalSubjectSuoritus'
import {
  IBDiplomanCoreSuoritus,
  isIBDiplomanCoreSuoritus
} from './IBDiplomanCoreSuoritus'
import {
  IBDiplomanOppiaineenSuoritus,
  isIBDiplomanOppiaineenSuoritus
} from './IBDiplomanOppiaineenSuoritus'

/**
 * IBDiplomanOsasuoritus
 *
 * @see `fi.oph.koski.schema.IBDiplomanOsasuoritus`
 */
export type IBDiplomanOsasuoritus =
  | IBDiplomanAdditionalSubjectSuoritus
  | IBDiplomanCoreSuoritus
  | IBDiplomanOppiaineenSuoritus

export const isIBDiplomanOsasuoritus = (a: any): a is IBDiplomanOsasuoritus =>
  isIBDiplomanAdditionalSubjectSuoritus(a) ||
  isIBDiplomanCoreSuoritus(a) ||
  isIBDiplomanOppiaineenSuoritus(a)
