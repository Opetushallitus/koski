import { pathPatternValidationRule } from '../components-v2/forms/ValidationRule'
import { pathToString } from '../components-v2/forms/validator'
import { isLukionOppiaineenSuoritus2019 } from '../types/fi/oph/koski/schema/LukionOppiaineenSuoritus2019'
import { isMuidenLukioOpintojenSuoritus2019 } from '../types/fi/oph/koski/schema/MuidenLukioOpintojenSuoritus2019'

type LukionPäätasonSuoritus = {
  vahvistus?: unknown
  osasuoritukset?: unknown[]
}

const puuttuuArviointi = (s: { arviointi?: unknown[] }): boolean =>
  (s.arviointi || []).length === 0

export const lukionOppiaineenArviointiVaaditaanVahvistetultaSuoritukselta =
  pathPatternValidationRule<LukionPäätasonSuoritus>(
    'suoritukset',
    '*'
  )((suoritus, path) =>
    suoritus.vahvistus === undefined
      ? []
      : (suoritus.osasuoritukset || []).flatMap((osasuoritus, index) => {
          const onOppiaine = isLukionOppiaineenSuoritus2019(osasuoritus)
          const onMuuSuoritus = isMuidenLukioOpintojenSuoritus2019(osasuoritus)
          if (!onOppiaine && !onMuuSuoritus) return []
          const osasuoritusPath = [...path, 'osasuoritukset', index.toString()]
          const omaVirhe =
            onOppiaine && puuttuuArviointi(osasuoritus)
              ? [
                  {
                    type: 'arviointiPuuttuuValmiiltaSuoritukselta' as const,
                    path: pathToString([...osasuoritusPath, 'arviointi'])
                  }
                ]
              : []
          const kurssienVirheet = (osasuoritus.osasuoritukset || []).flatMap(
            (kurssi, kurssiIndex) =>
              puuttuuArviointi(kurssi)
                ? [
                    {
                      type: 'arviointiPuuttuuValmiiltaSuoritukselta' as const,
                      path: pathToString([
                        ...osasuoritusPath,
                        'osasuoritukset',
                        kurssiIndex.toString(),
                        'arviointi'
                      ])
                    }
                  ]
                : []
          )
          return [...omaVirhe, ...kurssienVirheet]
        })
  )
