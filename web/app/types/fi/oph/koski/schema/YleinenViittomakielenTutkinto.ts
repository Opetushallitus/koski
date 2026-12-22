import { Koodistokoodiviite } from './Koodistokoodiviite'
import { LocalizedString } from './LocalizedString'

/**
 * YleinenViittomakielenTutkinto
 *
 * @see `fi.oph.koski.schema.YleinenViittomakielenTutkinto`
 */
export type YleinenViittomakielenTutkinto = {
  $class: 'fi.oph.koski.schema.YleinenViittomakielenTutkinto'
  tunniste: Koodistokoodiviite<'ykitutkintotaso', string>
  kieli: Koodistokoodiviite<'kielivalikoima', 'FSE' | 'FSS'>
}

export const YleinenViittomakielenTutkinto = (o: {
  tunniste: Koodistokoodiviite<'ykitutkintotaso', string>
  kieli: Koodistokoodiviite<'kielivalikoima', 'FSE' | 'FSS'>
}): YleinenViittomakielenTutkinto => ({
  $class: 'fi.oph.koski.schema.YleinenViittomakielenTutkinto',
  ...o
})

YleinenViittomakielenTutkinto.className =
  'fi.oph.koski.schema.YleinenViittomakielenTutkinto' as const

export const isYleinenViittomakielenTutkinto = (
  a: any
): a is YleinenViittomakielenTutkinto =>
  a?.$class === 'fi.oph.koski.schema.YleinenViittomakielenTutkinto'
