import { AktiivisetJaPäättyneetOpinnotIBDiplomanKoulutusmoduuli } from './AktiivisetJaPaattyneetOpinnotIBDiplomanKoulutusmoduuli'
import { Vahvistus } from './Vahvistus'
import { Toimipiste } from './Toimipiste'
import { Koodistokoodiviite } from '../schema/Koodistokoodiviite'
import { LocalizedString } from '../schema/LocalizedString'

/**
 * AktiivisetJaPäättyneetOpinnotIBDiplomanSuoritus
 *
 * @see `fi.oph.koski.aktiivisetjapaattyneetopinnot.AktiivisetJaPäättyneetOpinnotIBDiplomanSuoritus`
 */
export type AktiivisetJaPäättyneetOpinnotIBDiplomanSuoritus = {
  $class: 'fi.oph.koski.aktiivisetjapaattyneetopinnot.AktiivisetJaPäättyneetOpinnotIBDiplomanSuoritus'
  koulutusmoduuli: AktiivisetJaPäättyneetOpinnotIBDiplomanKoulutusmoduuli
  vahvistus?: Vahvistus
  toimipiste?: Toimipiste
  tyyppi: Koodistokoodiviite<string, 'ibdiplomaibo'>
}

export const AktiivisetJaPäättyneetOpinnotIBDiplomanSuoritus = (o: {
  koulutusmoduuli: AktiivisetJaPäättyneetOpinnotIBDiplomanKoulutusmoduuli
  vahvistus?: Vahvistus
  toimipiste?: Toimipiste
  tyyppi: Koodistokoodiviite<string, 'ibdiplomaibo'>
}): AktiivisetJaPäättyneetOpinnotIBDiplomanSuoritus => ({
  $class:
    'fi.oph.koski.aktiivisetjapaattyneetopinnot.AktiivisetJaPäättyneetOpinnotIBDiplomanSuoritus',
  ...o
})

AktiivisetJaPäättyneetOpinnotIBDiplomanSuoritus.className =
  'fi.oph.koski.aktiivisetjapaattyneetopinnot.AktiivisetJaPäättyneetOpinnotIBDiplomanSuoritus' as const

export const isAktiivisetJaPäättyneetOpinnotIBDiplomanSuoritus = (
  a: any
): a is AktiivisetJaPäättyneetOpinnotIBDiplomanSuoritus =>
  a?.$class ===
  'fi.oph.koski.aktiivisetjapaattyneetopinnot.AktiivisetJaPäättyneetOpinnotIBDiplomanSuoritus'
