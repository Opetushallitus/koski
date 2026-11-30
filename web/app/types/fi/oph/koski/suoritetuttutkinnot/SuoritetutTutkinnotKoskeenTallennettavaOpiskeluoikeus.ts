import {
  SuoritetutTutkinnotAmmatillinenOpiskeluoikeus,
  isSuoritetutTutkinnotAmmatillinenOpiskeluoikeus
} from './SuoritetutTutkinnotAmmatillinenOpiskeluoikeus'
import {
  SuoritetutTutkinnotDIAOpiskeluoikeus,
  isSuoritetutTutkinnotDIAOpiskeluoikeus
} from './SuoritetutTutkinnotDIAOpiskeluoikeus'
import {
  SuoritetutTutkinnotEBTutkinnonOpiskeluoikeus,
  isSuoritetutTutkinnotEBTutkinnonOpiskeluoikeus
} from './SuoritetutTutkinnotEBTutkinnonOpiskeluoikeus'
import {
  SuoritetutTutkinnotIBDiplomaOpiskeluoikeus,
  isSuoritetutTutkinnotIBDiplomaOpiskeluoikeus
} from './SuoritetutTutkinnotIBDiplomaOpiskeluoikeus'

/**
 * SuoritetutTutkinnotKoskeenTallennettavaOpiskeluoikeus
 *
 * @see `fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotKoskeenTallennettavaOpiskeluoikeus`
 */
export type SuoritetutTutkinnotKoskeenTallennettavaOpiskeluoikeus =
  | SuoritetutTutkinnotAmmatillinenOpiskeluoikeus
  | SuoritetutTutkinnotDIAOpiskeluoikeus
  | SuoritetutTutkinnotEBTutkinnonOpiskeluoikeus
  | SuoritetutTutkinnotIBDiplomaOpiskeluoikeus

export const isSuoritetutTutkinnotKoskeenTallennettavaOpiskeluoikeus = (
  a: any
): a is SuoritetutTutkinnotKoskeenTallennettavaOpiskeluoikeus =>
  isSuoritetutTutkinnotAmmatillinenOpiskeluoikeus(a) ||
  isSuoritetutTutkinnotDIAOpiskeluoikeus(a) ||
  isSuoritetutTutkinnotEBTutkinnonOpiskeluoikeus(a) ||
  isSuoritetutTutkinnotIBDiplomaOpiskeluoikeus(a)
