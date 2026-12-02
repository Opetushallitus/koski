import { Koodistokoodiviite } from '../schema/Koodistokoodiviite'
import { LocalizedString } from '../schema/LocalizedString'
import { Koulutustoimija } from './Koulutustoimija'
import { SuoritetutTutkinnotIBDiplomanSuoritus } from './SuoritetutTutkinnotIBDiplomanSuoritus'
import { Oppilaitos } from './Oppilaitos'

/**
 * SuoritetutTutkinnotIBDiplomaOpiskeluoikeus
 *
 * @see `fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomaOpiskeluoikeus`
 */
export type SuoritetutTutkinnotIBDiplomaOpiskeluoikeus = {
  $class: 'fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomaOpiskeluoikeus'
  tyyppi: Koodistokoodiviite<'opiskeluoikeudentyyppi', 'ibdiplomaibo'>
  oid?: string
  koulutustoimija?: Koulutustoimija
  versionumero?: number
  suoritukset: Array<SuoritetutTutkinnotIBDiplomanSuoritus>
  oppilaitos?: Oppilaitos
}

export const SuoritetutTutkinnotIBDiplomaOpiskeluoikeus = (
  o: {
    tyyppi?: Koodistokoodiviite<'opiskeluoikeudentyyppi', 'ibdiplomaibo'>
    oid?: string
    koulutustoimija?: Koulutustoimija
    versionumero?: number
    suoritukset?: Array<SuoritetutTutkinnotIBDiplomanSuoritus>
    oppilaitos?: Oppilaitos
  } = {}
): SuoritetutTutkinnotIBDiplomaOpiskeluoikeus => ({
  tyyppi: Koodistokoodiviite({
    koodiarvo: 'ibdiplomaibo',
    koodistoUri: 'opiskeluoikeudentyyppi'
  }),
  suoritukset: [],
  $class:
    'fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomaOpiskeluoikeus',
  ...o
})

SuoritetutTutkinnotIBDiplomaOpiskeluoikeus.className =
  'fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomaOpiskeluoikeus' as const

export const isSuoritetutTutkinnotIBDiplomaOpiskeluoikeus = (
  a: any
): a is SuoritetutTutkinnotIBDiplomaOpiskeluoikeus =>
  a?.$class ===
  'fi.oph.koski.suoritetuttutkinnot.SuoritetutTutkinnotIBDiplomaOpiskeluoikeus'
