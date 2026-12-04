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
import {
  SuoritetutTutkinnotKorkeakoulunOpiskeluoikeus,
  isSuoritetutTutkinnotKorkeakoulunOpiskeluoikeus
} from './SuoritetutTutkinnotKorkeakoulunOpiskeluoikeus'
import {
  SuoritetutTutkinnotYlioppilastutkinnonOpiskeluoikeus,
  isSuoritetutTutkinnotYlioppilastutkinnonOpiskeluoikeus
} from './SuoritetutTutkinnotYlioppilastutkinnonOpiskeluoikeus'

/**
 * SuoritetutTutkinnotOpiskeluoikeus
 *
 * @see `fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotOpiskeluoikeus`
 */
export type SuoritetutTutkinnotOpiskeluoikeus =
  | SuoritetutTutkinnotAmmatillinenOpiskeluoikeus
  | SuoritetutTutkinnotDIAOpiskeluoikeus
  | SuoritetutTutkinnotEBTutkinnonOpiskeluoikeus
  | SuoritetutTutkinnotIBDiplomaOpiskeluoikeus
  | SuoritetutTutkinnotKorkeakoulunOpiskeluoikeus
  | SuoritetutTutkinnotYlioppilastutkinnonOpiskeluoikeus

export const isSuoritetutTutkinnotOpiskeluoikeus = (
  a: any
): a is SuoritetutTutkinnotOpiskeluoikeus =>
  isSuoritetutTutkinnotAmmatillinenOpiskeluoikeus(a) ||
  isSuoritetutTutkinnotDIAOpiskeluoikeus(a) ||
  isSuoritetutTutkinnotEBTutkinnonOpiskeluoikeus(a) ||
  isSuoritetutTutkinnotIBDiplomaOpiskeluoikeus(a) ||
  isSuoritetutTutkinnotKorkeakoulunOpiskeluoikeus(a) ||
  isSuoritetutTutkinnotYlioppilastutkinnonOpiskeluoikeus(a)
