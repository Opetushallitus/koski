import { Koodistokoodiviite } from './Koodistokoodiviite'
import { LocalizedString } from './LocalizedString'

/**
 * Ahvenanmaan perusopetuksen toiminta-alueen tunnistetiedot
 *
 * @see `fi.oph.koski.schema.AhvenanmaanPerusopetuksenToimintaAlue`
 */
export type AhvenanmaanPerusopetuksenToimintaAlue = {
  $class: 'fi.oph.koski.schema.AhvenanmaanPerusopetuksenToimintaAlue'
  tunniste: Koodistokoodiviite<'ahvenanmaanperusopetuksentoimintaalue', string>
}

export const AhvenanmaanPerusopetuksenToimintaAlue = (o: {
  tunniste: Koodistokoodiviite<'ahvenanmaanperusopetuksentoimintaalue', string>
}): AhvenanmaanPerusopetuksenToimintaAlue => ({
  $class: 'fi.oph.koski.schema.AhvenanmaanPerusopetuksenToimintaAlue',
  ...o
})

AhvenanmaanPerusopetuksenToimintaAlue.className =
  'fi.oph.koski.schema.AhvenanmaanPerusopetuksenToimintaAlue' as const

export const isAhvenanmaanPerusopetuksenToimintaAlue = (
  a: any
): a is AhvenanmaanPerusopetuksenToimintaAlue =>
  a?.$class === 'fi.oph.koski.schema.AhvenanmaanPerusopetuksenToimintaAlue'
