import { Koodistokoodiviite } from './Koodistokoodiviite'
import { LocalizedString } from './LocalizedString'
import { JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa } from './JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa'
import { AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus } from './AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus'

/**
 * Yhteisten tutkinnon osien osa-alueita, lukio-opintoja tai muita jatko-opintovalmiuksia tukevia opintoja
 *
 * @see `fi.oph.koski.schema.AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus`
 */
export type AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus =
  {
    $class: 'fi.oph.koski.schema.AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus'
    tyyppi: Koodistokoodiviite<'suorituksentyyppi', 'ammatillisentutkinnonosa'>
    tila?: Koodistokoodiviite<'suorituksentila', string>
    koulutusmoduuli: JatkoOpintovalmiuksiaTukeviaOpintojaTutkinnonOsa
    tutkinnonOsanRyhmä?: Koodistokoodiviite<
      'ammatillisentutkinnonosanryhma',
      '1'
    >
    osasuoritukset?: Array<AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus>
  }

export const AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus =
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
  ): AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus => ({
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
      'fi.oph.koski.schema.AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus',
    ...o
  })

AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus.className =
  'fi.oph.koski.schema.AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus' as const

export const isAhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus =
  (
    a: any
  ): a is AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus =>
    a?.$class ===
    'fi.oph.koski.schema.AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus'
