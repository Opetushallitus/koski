import { PaikallinenKoodi } from './PaikallinenKoodi'
import { LocalizedString } from './LocalizedString'
import { LaajuusOsaamispisteissä } from './LaajuusOsaamispisteissa'

/**
 * AhvenanmaanPaikallinenLukionOpinto
 *
 * @see `fi.oph.koski.schema.AhvenanmaanPaikallinenLukionOpinto`
 */
export type AhvenanmaanPaikallinenLukionOpinto = {
  $class: 'fi.oph.koski.schema.AhvenanmaanPaikallinenLukionOpinto'
  tunniste: PaikallinenKoodi
  kuvaus: LocalizedString
  laajuus?: LaajuusOsaamispisteissä
}

export const AhvenanmaanPaikallinenLukionOpinto = (o: {
  tunniste: PaikallinenKoodi
  kuvaus: LocalizedString
  laajuus?: LaajuusOsaamispisteissä
}): AhvenanmaanPaikallinenLukionOpinto => ({
  $class: 'fi.oph.koski.schema.AhvenanmaanPaikallinenLukionOpinto',
  ...o
})

AhvenanmaanPaikallinenLukionOpinto.className =
  'fi.oph.koski.schema.AhvenanmaanPaikallinenLukionOpinto' as const

export const isAhvenanmaanPaikallinenLukionOpinto = (
  a: any
): a is AhvenanmaanPaikallinenLukionOpinto =>
  a?.$class === 'fi.oph.koski.schema.AhvenanmaanPaikallinenLukionOpinto'
