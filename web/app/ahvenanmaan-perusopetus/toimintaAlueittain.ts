import { AhvenanmaanPerusopetuksenOpiskeluoikeus } from '../types/fi/oph/koski/schema/AhvenanmaanPerusopetuksenOpiskeluoikeus'
import { AhvenanmaanPerusopetuksenToimintaAlue } from '../types/fi/oph/koski/schema/AhvenanmaanPerusopetuksenToimintaAlue'
import {
  AhvenanmaanPerusopetuksenToimintaAlueenSuoritus,
  isAhvenanmaanPerusopetuksenToimintaAlueenSuoritus
} from '../types/fi/oph/koski/schema/AhvenanmaanPerusopetuksenToimintaAlueenSuoritus'
import { Koodistokoodiviite } from '../types/fi/oph/koski/schema/Koodistokoodiviite'

// Rakenteellinen tyyppi, ks. perusopetus-v2/toimintaAlueittain.ts.
type TyypitettyOsasuoritus = { $class: string }

export const sisältääToimintaAlueita = (
  osasuoritukset: TyypitettyOsasuoritus[]
): boolean =>
  osasuoritukset.some(isAhvenanmaanPerusopetuksenToimintaAlueenSuoritus)

/**
 * Kirjaustavan oletus, kun suorituksen omista osasuorituksista ei voi päätellä
 * mitään. Ahvenanmaan lisätiedoissa ei ole toiminta-alueittain opiskelusta
 * kertovaa kenttää kuten manner-Suomessa, joten oletus päätellään
 * opiskeluoikeuden muista suorituksista.
 */
export const isToimintaAlueittainOpiskelu = (
  opiskeluoikeus: AhvenanmaanPerusopetuksenOpiskeluoikeus
): boolean =>
  opiskeluoikeus.suoritukset.some((s) =>
    sisältääToimintaAlueita(s.osasuoritukset || [])
  )

export const toimintaAlueidenSuoritukset =
  (): AhvenanmaanPerusopetuksenToimintaAlueenSuoritus[] =>
    ['1', '2', '3', '4', '5'].map((koodiarvo) =>
      AhvenanmaanPerusopetuksenToimintaAlueenSuoritus({
        koulutusmoduuli: AhvenanmaanPerusopetuksenToimintaAlue({
          tunniste: Koodistokoodiviite({
            koodiarvo,
            koodistoUri: 'ahvenanmaanperusopetuksentoimintaalue'
          })
        })
      })
    )
