import { AmmatillinenArviointi } from './AmmatillinenArviointi'
import { Koodistokoodiviite } from './Koodistokoodiviite'
import { LocalizedString } from './LocalizedString'
import { AmmatillisenTutkinnonOsanLisätieto } from './AmmatillisenTutkinnonOsanLisatieto'
import { AhvenanmaanPaikallinenLukionOpinto } from './AhvenanmaanPaikallinenLukionOpinto'
import { OsaamisenTunnustaminen } from './OsaamisenTunnustaminen'

/**
 * AhvenanmaanLukioOpintojenSuoritus
 *
 * @see `fi.oph.koski.schema.AhvenanmaanLukioOpintojenSuoritus`
 */
export type AhvenanmaanLukioOpintojenSuoritus = {
  $class: 'fi.oph.koski.schema.AhvenanmaanLukioOpintojenSuoritus'
  arviointi?: Array<AmmatillinenArviointi>
  tyyppi: Koodistokoodiviite<'suorituksentyyppi', 'ammatillinenlukionopintoja'>
  suorituskieli?: Koodistokoodiviite<'kieli', string>
  lisätiedot?: Array<AmmatillisenTutkinnonOsanLisätieto>
  koulutusmoduuli: AhvenanmaanPaikallinenLukionOpinto
  tunnustettu?: OsaamisenTunnustaminen
  tila?: Koodistokoodiviite<'suorituksentila', string>
  alkamispäivä?: string
}

export const AhvenanmaanLukioOpintojenSuoritus = (o: {
  arviointi?: Array<AmmatillinenArviointi>
  tyyppi?: Koodistokoodiviite<'suorituksentyyppi', 'ammatillinenlukionopintoja'>
  suorituskieli?: Koodistokoodiviite<'kieli', string>
  lisätiedot?: Array<AmmatillisenTutkinnonOsanLisätieto>
  koulutusmoduuli: AhvenanmaanPaikallinenLukionOpinto
  tunnustettu?: OsaamisenTunnustaminen
  tila?: Koodistokoodiviite<'suorituksentila', string>
  alkamispäivä?: string
}): AhvenanmaanLukioOpintojenSuoritus => ({
  tyyppi: Koodistokoodiviite({
    koodiarvo: 'ammatillinenlukionopintoja',
    koodistoUri: 'suorituksentyyppi'
  }),
  $class: 'fi.oph.koski.schema.AhvenanmaanLukioOpintojenSuoritus',
  ...o
})

AhvenanmaanLukioOpintojenSuoritus.className =
  'fi.oph.koski.schema.AhvenanmaanLukioOpintojenSuoritus' as const

export const isAhvenanmaanLukioOpintojenSuoritus = (
  a: any
): a is AhvenanmaanLukioOpintojenSuoritus =>
  a?.$class === 'fi.oph.koski.schema.AhvenanmaanLukioOpintojenSuoritus'
