import {
  AhvenanmaanLukioOpintojenSuoritus,
  isAhvenanmaanLukioOpintojenSuoritus
} from './AhvenanmaanLukioOpintojenSuoritus'
import {
  MuidenOpintovalmiuksiaTukevienOpintojenSuoritus,
  isMuidenOpintovalmiuksiaTukevienOpintojenSuoritus
} from './MuidenOpintovalmiuksiaTukevienOpintojenSuoritus'
import {
  YhteisenTutkinnonOsanOsaAlueenSuoritus,
  isYhteisenTutkinnonOsanOsaAlueenSuoritus
} from './YhteisenTutkinnonOsanOsaAlueenSuoritus'

/**
 * AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus
 *
 * @see `fi.oph.koski.schema.AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus`
 */
export type AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus =
  | AhvenanmaanLukioOpintojenSuoritus
  | MuidenOpintovalmiuksiaTukevienOpintojenSuoritus
  | YhteisenTutkinnonOsanOsaAlueenSuoritus

export const isAhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus =
  (
    a: any
  ): a is AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus =>
    isAhvenanmaanLukioOpintojenSuoritus(a) ||
    isMuidenOpintovalmiuksiaTukevienOpintojenSuoritus(a) ||
    isYhteisenTutkinnonOsanOsaAlueenSuoritus(a)
