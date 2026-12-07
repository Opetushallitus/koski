import { Koodistokoodiviite } from './Koodistokoodiviite'
import { LocalizedString } from './LocalizedString'
import { JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa } from './JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa'
import { AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus } from './AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus'

/**
 * Yhteisten tutkinnon osien osa-alueita, lukio-opintoja tai muita jatko-opintovalmiuksia tukevia opintoja
 *
 * @see `fi.oph.koski.schema.AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus`
 */
export type AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus =
  {
    $class: 'fi.oph.koski.schema.AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus'
    tyyppi: Koodistokoodiviite<'suorituksentyyppi', 'ammatillisentutkinnonosa'>
    tila?: Koodistokoodiviite<'suorituksentila', string>
    koulutusmoduuli: JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa
    tutkinnonOsanRyhmä?: Koodistokoodiviite<
      'ammatillisentutkinnonosanryhma',
      '1'
    >
    osasuoritukset?: Array<AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus>
  }

export const AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus =
  (
    o: {
      tyyppi?: Koodistokoodiviite<
        'suorituksentyyppi',
        'ammatillisentutkinnonosa'
      >
      tila?: Koodistokoodiviite<'suorituksentila', string>
      koulutusmoduuli?: JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa
      tutkinnonOsanRyhmä?: Koodistokoodiviite<
        'ammatillisentutkinnonosanryhma',
        '1'
      >
      osasuoritukset?: Array<AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus>
    } = {}
  ): AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus => ({
    tyyppi: Koodistokoodiviite({
      koodiarvo: 'ammatillisentutkinnonosa',
      koodistoUri: 'suorituksentyyppi'
    }),
    koulutusmoduuli: JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa({
      tunniste: Koodistokoodiviite({
        koodiarvo: '1',
        koodistoUri: 'tutkinnonosatvalinnanmahdollisuus'
      })
    }),
    $class:
      'fi.oph.koski.schema.AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus',
    ...o
  })

AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus.className =
  'fi.oph.koski.schema.AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus' as const

export const isAhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus =
  (
    a: any
  ): a is AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus =>
    a?.$class ===
    'fi.oph.koski.schema.AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus'
