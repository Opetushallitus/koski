import { Ulkomaanjakso } from './Ulkomaanjakso'

/**
 * AhvenanmaanAmmatillisenOpiskeluoikeudenLisätiedot
 *
 * @see `fi.oph.koski.schema.AhvenanmaanAmmatillisenOpiskeluoikeudenLisätiedot`
 */
export type AhvenanmaanAmmatillisenOpiskeluoikeudenLisätiedot = {
  $class: 'fi.oph.koski.schema.AhvenanmaanAmmatillisenOpiskeluoikeudenLisätiedot'
  ulkomaanjaksot?: Array<Ulkomaanjakso>
  siirtynytUusiinTutkinnonPerusteisiin?: boolean
}

export const AhvenanmaanAmmatillisenOpiskeluoikeudenLisätiedot = (
  o: {
    ulkomaanjaksot?: Array<Ulkomaanjakso>
    siirtynytUusiinTutkinnonPerusteisiin?: boolean
  } = {}
): AhvenanmaanAmmatillisenOpiskeluoikeudenLisätiedot => ({
  $class:
    'fi.oph.koski.schema.AhvenanmaanAmmatillisenOpiskeluoikeudenLisätiedot',
  ...o
})

AhvenanmaanAmmatillisenOpiskeluoikeudenLisätiedot.className =
  'fi.oph.koski.schema.AhvenanmaanAmmatillisenOpiskeluoikeudenLisätiedot' as const

export const isAhvenanmaanAmmatillisenOpiskeluoikeudenLisätiedot = (
  a: any
): a is AhvenanmaanAmmatillisenOpiskeluoikeudenLisätiedot =>
  a?.$class ===
  'fi.oph.koski.schema.AhvenanmaanAmmatillisenOpiskeluoikeudenLisätiedot'
