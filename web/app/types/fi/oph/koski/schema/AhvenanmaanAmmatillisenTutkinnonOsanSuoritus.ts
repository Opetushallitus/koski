import {
  AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus,
  isAhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus
} from './AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus'
import {
  AmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus,
  isAmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus
} from './AmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus'
import {
  MuunAmmatillisenTutkinnonOsanSuoritus,
  isMuunAmmatillisenTutkinnonOsanSuoritus
} from './MuunAmmatillisenTutkinnonOsanSuoritus'
import {
  YhteisenAmmatillisenTutkinnonOsanSuoritus,
  isYhteisenAmmatillisenTutkinnonOsanSuoritus
} from './YhteisenAmmatillisenTutkinnonOsanSuoritus'

/**
 * AhvenanmaanAmmatillisenTutkinnonOsanSuoritus
 *
 * @see `fi.oph.koski.schema.AhvenanmaanAmmatillisenTutkinnonOsanSuoritus`
 */
export type AhvenanmaanAmmatillisenTutkinnonOsanSuoritus =
  | AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus
  | AmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus
  | MuunAmmatillisenTutkinnonOsanSuoritus
  | YhteisenAmmatillisenTutkinnonOsanSuoritus

export const isAhvenanmaanAmmatillisenTutkinnonOsanSuoritus = (
  a: any
): a is AhvenanmaanAmmatillisenTutkinnonOsanSuoritus =>
  isAhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
    a
  ) ||
  isAmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus(a) ||
  isMuunAmmatillisenTutkinnonOsanSuoritus(a) ||
  isYhteisenAmmatillisenTutkinnonOsanSuoritus(a)
