import { SuoritetutTutkinnotKoodistokoodiviite } from './SuoritetutTutkinnotKoodistokoodiviite'
import { Koodistokoodiviite } from '../schema/Koodistokoodiviite'
import { LocalizedString } from '../schema/LocalizedString'

/**
 * SuoritetutTutkinnotIBDiplomanKoulutusmoduuli
 *
 * @see `fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomanKoulutusmoduuli`
 */
export type SuoritetutTutkinnotIBDiplomanKoulutusmoduuli = {
  $class: 'fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomanKoulutusmoduuli'
  tunniste: SuoritetutTutkinnotKoodistokoodiviite
  eurooppalainenTutkintojenViitekehysEQF?: Koodistokoodiviite<'eqf', string>
  kansallinenTutkintojenViitekehysNQF?: Koodistokoodiviite<'nqf', string>
}

export const SuoritetutTutkinnotIBDiplomanKoulutusmoduuli = (o: {
  tunniste: SuoritetutTutkinnotKoodistokoodiviite
  eurooppalainenTutkintojenViitekehysEQF?: Koodistokoodiviite<'eqf', string>
  kansallinenTutkintojenViitekehysNQF?: Koodistokoodiviite<'nqf', string>
}): SuoritetutTutkinnotIBDiplomanKoulutusmoduuli => ({
  $class:
    'fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomanKoulutusmoduuli',
  ...o
})

SuoritetutTutkinnotIBDiplomanKoulutusmoduuli.className =
  'fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomanKoulutusmoduuli' as const

export const isSuoritetutTutkinnotIBDiplomanKoulutusmoduuli = (
  a: any
): a is SuoritetutTutkinnotIBDiplomanKoulutusmoduuli =>
  a?.$class ===
  'fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomanKoulutusmoduuli'
