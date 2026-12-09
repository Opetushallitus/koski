import React from 'react'
import { LukionMuuModuuliMuissaOpinnoissa2019 } from '../types/fi/oph/koski/schema/LukionMuuModuuliMuissaOpinnoissa2019'
import { LukionVieraanKielenModuuliMuissaOpinnoissa2019 } from '../types/fi/oph/koski/schema/LukionVieraanKielenModuuliMuissaOpinnoissa2019'
import { LukionModuulinSuoritusMuissaOpinnoissa2019 } from '../types/fi/oph/koski/schema/LukionModuulinSuoritusMuissaOpinnoissa2019'
import { LukionModuulinTaiPaikallisenOpintojaksonSuoritusMuissaOpinnoissa2019 } from '../types/fi/oph/koski/schema/LukionModuulinTaiPaikallisenOpintojaksonSuoritusMuissaOpinnoissa2019'
import { UusiLukionModuuliModaali } from './UusiLukionModuuli'

export const UusiLukionMuuSuoritusModuuli: React.FC<{
  olemassaOlevatKoodiarvot: string[]
  onAdd: (
    kurssi: LukionModuulinTaiPaikallisenOpintojaksonSuoritusMuissaOpinnoissa2019
  ) => void
  onClose: () => void
}> = ({ olemassaOlevatKoodiarvot, onAdd, onClose }) => (
  <UusiLukionModuuliModaali
    olemassaOlevatKoodiarvot={olemassaOlevatKoodiarvot}
    kysyKieli
    buildValtakunnallinenSuoritus={(tunniste, laajuus, kieli, pakollinen) =>
      LukionModuulinSuoritusMuissaOpinnoissa2019({
        koulutusmoduuli: kieli
          ? LukionVieraanKielenModuuliMuissaOpinnoissa2019({
              tunniste,
              laajuus,
              pakollinen,
              kieli
            })
          : LukionMuuModuuliMuissaOpinnoissa2019({
              tunniste,
              laajuus,
              pakollinen
            })
      })
    }
    onAdd={onAdd}
    onClose={onClose}
  />
)
