import { useMemo } from 'react'
import {
  DialogField,
  useDialogField
} from '../../components-v2/createdialog/DialogField'
import { IBCoreKurssi } from '../../types/fi/oph/koski/schema/IBCoreKurssi'
import { IBCoreKurssinSuoritus } from '../../types/fi/oph/koski/schema/IBCoreKurssinSuoritus'
import { Koodistokoodiviite } from '../../types/fi/oph/koski/schema/Koodistokoodiviite'
import { LaajuusOpintopisteissä } from '../../types/fi/oph/koski/schema/LaajuusOpintopisteissa'
import { LocalizedString } from '../../types/fi/oph/koski/schema/LocalizedString'
import { PaikallinenKoodi } from '../../types/fi/oph/koski/schema/PaikallinenKoodi'
import { isValidPaikallinenKoodi } from '../oppiaineet/tunnisteet'
import { uusiPaikallinenKey } from './options'

export const UusiIBCoreKurssiKey = uusiPaikallinenKey('ibcore')

export type IBCoreKurssiState = {
  tunniste: DialogField<PaikallinenKoodi>
  kuvaus: DialogField<LocalizedString>
  laajuus: DialogField<LaajuusOpintopisteissä>
  pakollinen: DialogField<boolean>
  suorituskieli: DialogField<Koodistokoodiviite<'kieli'>>
  result: IBCoreKurssinSuoritus | null
}

export const useIBCoreKurssiState = (): IBCoreKurssiState => {
  const tunniste = useDialogField<PaikallinenKoodi>(true)
  const tunnisteSelected = !!tunniste.value
  const kuvaus = useDialogField<LocalizedString>(tunnisteSelected)
  const laajuus = useDialogField<LaajuusOpintopisteissä>(tunnisteSelected, () =>
    LaajuusOpintopisteissä({ arvo: 1 })
  )
  const pakollinen = useDialogField<boolean>(tunnisteSelected)
  const suorituskieli =
    useDialogField<Koodistokoodiviite<'kieli'>>(tunnisteSelected)

  const result = useMemo(
    () =>
      isValidPaikallinenKoodi(tunniste.value) &&
      kuvaus.value &&
      (laajuus.value?.arvo || 0) > 0
        ? IBCoreKurssinSuoritus({
            koulutusmoduuli: IBCoreKurssi({
              kuvaus: kuvaus.value,
              tunniste: tunniste.value,
              laajuus: laajuus.value,
              pakollinen: !!pakollinen.value
            }),
            suorituskieli: suorituskieli.value
          })
        : null,
    [
      tunniste.value,
      kuvaus.value,
      laajuus.value,
      pakollinen.value,
      suorituskieli.value
    ]
  )

  return { tunniste, kuvaus, laajuus, pakollinen, suorituskieli, result }
}
