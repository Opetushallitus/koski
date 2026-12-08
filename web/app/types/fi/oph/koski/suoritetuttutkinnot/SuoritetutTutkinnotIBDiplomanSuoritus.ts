import { SuoritetutTutkinnotIBDiplomanKoulutusmoduuli } from './SuoritetutTutkinnotIBDiplomanKoulutusmoduuli'
import { Toimipiste } from './Toimipiste'
import { Vahvistus } from './Vahvistus'
import { Koodistokoodiviite } from '../schema/Koodistokoodiviite'
import { LocalizedString } from '../schema/LocalizedString'

/**
 * SuoritetutTutkinnotIBDiplomanSuoritus
 *
 * @see `fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomanSuoritus`
 */
export type SuoritetutTutkinnotIBDiplomanSuoritus = {
  $class: 'fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomanSuoritus'
  koulutusmoduuli: SuoritetutTutkinnotIBDiplomanKoulutusmoduuli
  toimipiste?: Toimipiste
  vahvistus?: Vahvistus
  tyyppi: Koodistokoodiviite<string, 'ibdiplomaibo'>
}

export const SuoritetutTutkinnotIBDiplomanSuoritus = (o: {
  koulutusmoduuli: SuoritetutTutkinnotIBDiplomanKoulutusmoduuli
  toimipiste?: Toimipiste
  vahvistus?: Vahvistus
  tyyppi: Koodistokoodiviite<string, 'ibdiplomaibo'>
}): SuoritetutTutkinnotIBDiplomanSuoritus => ({
  $class:
    'fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomanSuoritus',
  ...o
})

SuoritetutTutkinnotIBDiplomanSuoritus.className =
  'fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomanSuoritus' as const

export const isSuoritetutTutkinnotIBDiplomanSuoritus = (
  a: any
): a is SuoritetutTutkinnotIBDiplomanSuoritus =>
  a?.$class ===
  'fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomanSuoritus'
