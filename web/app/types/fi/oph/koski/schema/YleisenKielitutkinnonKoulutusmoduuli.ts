import {
  YleinenKielitutkinto,
  isYleinenKielitutkinto
} from './YleinenKielitutkinto'
import {
  YleinenViittomakielenTutkinto,
  isYleinenViittomakielenTutkinto
} from './YleinenViittomakielenTutkinto'

/**
 * YleisenKielitutkinnonKoulutusmoduuli
 *
 * @see `fi.oph.koski.schema.YleisenKielitutkinnonKoulutusmoduuli`
 */
export type YleisenKielitutkinnonKoulutusmoduuli =
  YleinenKielitutkinto | YleinenViittomakielenTutkinto

export const isYleisenKielitutkinnonKoulutusmoduuli = (
  a: any
): a is YleisenKielitutkinnonKoulutusmoduuli =>
  isYleinenKielitutkinto(a) || isYleinenViittomakielenTutkinto(a)
