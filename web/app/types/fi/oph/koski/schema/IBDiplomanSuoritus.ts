import { IBExaminationSession } from './IBExaminationSession'
import { Koodistokoodiviite } from './Koodistokoodiviite'
import { LocalizedString } from './LocalizedString'
import { IBTutkinto } from './IBTutkinto'
import { OrganisaatioWithOid } from './OrganisaatioWithOid'
import { IBDiplomanOsasuoritus } from './IBDiplomanOsasuoritus'
import { Päivämäärävahvistus } from './Paivamaaravahvistus'

/**
 * IBDiplomanSuoritus
 *
 * @see `fi.oph.koski.schema.IBDiplomanSuoritus`
 */
export type IBDiplomanSuoritus = {
  $class: 'fi.oph.koski.schema.IBDiplomanSuoritus'
  examinationSession: IBExaminationSession
  tyyppi: Koodistokoodiviite<'suorituksentyyppi', 'ibdiplomaibo'>
  tila?: Koodistokoodiviite<'suorituksentila', string>
  result: Koodistokoodiviite<'ibdiplomaresult', string>
  retake: boolean
  totalPoints?: number
  koulutusmoduuli: IBTutkinto
  toimipiste: OrganisaatioWithOid
  osasuoritukset?: Array<IBDiplomanOsasuoritus>
  corePoints?: number
  vahvistus?: Päivämäärävahvistus
}

export const IBDiplomanSuoritus = (o: {
  examinationSession: IBExaminationSession
  tyyppi?: Koodistokoodiviite<'suorituksentyyppi', 'ibdiplomaibo'>
  tila?: Koodistokoodiviite<'suorituksentila', string>
  result: Koodistokoodiviite<'ibdiplomaresult', string>
  retake: boolean
  totalPoints?: number
  koulutusmoduuli?: IBTutkinto
  toimipiste: OrganisaatioWithOid
  osasuoritukset?: Array<IBDiplomanOsasuoritus>
  corePoints?: number
  vahvistus?: Päivämäärävahvistus
}): IBDiplomanSuoritus => ({
  tyyppi: Koodistokoodiviite({
    koodiarvo: 'ibdiplomaibo',
    koodistoUri: 'suorituksentyyppi'
  }),
  koulutusmoduuli: IBTutkinto({
    tunniste: Koodistokoodiviite({
      koodiarvo: '301102',
      koodistoUri: 'koulutus'
    })
  }),
  $class: 'fi.oph.koski.schema.IBDiplomanSuoritus',
  ...o
})

IBDiplomanSuoritus.className = 'fi.oph.koski.schema.IBDiplomanSuoritus' as const

export const isIBDiplomanSuoritus = (a: any): a is IBDiplomanSuoritus =>
  a?.$class === 'fi.oph.koski.schema.IBDiplomanSuoritus'
