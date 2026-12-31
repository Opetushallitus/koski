import React, { useCallback, useMemo } from 'react'
import { usePreferences } from '../../appstate/preferences'
import {
  Modal,
  ModalBody,
  ModalFooter,
  ModalTitle
} from '../../components-v2/containers/Modal'
import { Checkbox } from '../../components-v2/controls/Checkbox'
import { FlatButton } from '../../components-v2/controls/FlatButton'
import { RaisedButton } from '../../components-v2/controls/RaisedButton'
import {
  paikallinenKoodiToOption,
  Select,
  SelectOption
} from '../../components-v2/controls/Select'
import { LaajuusOpintopisteissäEdit } from '../../components-v2/opiskeluoikeus/LaajuusField'
import { KoodistoSelect } from '../../components-v2/opiskeluoikeus/KoodistoSelect'
import { AddOppiaineenOsasuoritusDialog } from '../../components-v2/opiskeluoikeus/OppiaineTable'
import {
  paikallinenKoulutus,
  PaikallinenKoulutus,
  PaikallinenKoulutusFields
} from '../../components-v2/opiskeluoikeus/PaikallinenKoulutusFields'
import { localize, t } from '../../i18n/i18n'
import { IBCoreKurssi } from '../../types/fi/oph/koski/schema/IBCoreKurssi'
import { IBCoreKurssinSuoritus } from '../../types/fi/oph/koski/schema/IBCoreKurssinSuoritus'
import {
  isPaikallinenKoodi,
  PaikallinenKoodi
} from '../../types/fi/oph/koski/schema/PaikallinenKoodi'
import { koodiviiteEquals, koodiviiteId } from '../../util/koodisto'
import {
  UusiIBCoreKurssiKey,
  useIBCoreKurssiState
} from '../state/ibCoreKurssi'

export const UusiIBCoreOsasuoritusDialog: AddOppiaineenOsasuoritusDialog<
  IBCoreKurssinSuoritus
> = ({ onAdd, onClose, organisaatioOid }) => {
  const {
    preferences: kurssit,
    store: storeKurssi,
    remove: removeKurssi
  } = usePreferences<IBCoreKurssi>(organisaatioOid, 'ibcorekurssi')

  const state = useIBCoreKurssiState()

  const tunnisteOptions = useMemo(
    () => [
      ...kurssit.map((kurssi) =>
        paikallinenKoodiToOption(kurssi.tunniste, { removable: true })
      ),
      { key: UusiIBCoreKurssiKey, label: t('Lisää uusi') }
    ],
    [kurssit]
  )

  const onTunniste = useCallback(
    (option?: SelectOption<PaikallinenKoodi>) => {
      const tunniste = option?.value
      if (option?.key === UusiIBCoreKurssiKey) {
        state.tunniste.set(
          PaikallinenKoodi({ koodiarvo: '', nimi: localize('') })
        )
        state.kuvaus.set(localize(''))
      } else if (isPaikallinenKoodi(tunniste)) {
        const kurssi = kurssit.find((k) =>
          koodiviiteEquals(tunniste)(k.tunniste)
        )
        state.tunniste.set(tunniste)
        state.kuvaus.set(kurssi?.kuvaus)
      }
    },
    [kurssit, state.kuvaus, state.tunniste]
  )

  const onPaikallinenKoulutus = useCallback(
    (paikallinen?: PaikallinenKoulutus) => {
      if (paikallinen) {
        state.tunniste.set(
          PaikallinenKoodi({
            koodiarvo: paikallinen.koodiarvo,
            nimi: localize(paikallinen.nimi)
          })
        )
        state.kuvaus.set(localize(paikallinen.kuvaus))
      }
    },
    [state.kuvaus, state.tunniste]
  )

  const addOsasuoritus = useCallback(() => {
    const kurssi = state.result
    if (kurssi) {
      onAdd(kurssi)
      storeKurssi(
        koodiviiteId(kurssi.koulutusmoduuli.tunniste),
        kurssi.koulutusmoduuli
      )
    }
  }, [onAdd, state.result, storeKurssi])

  const onRemoveTunniste = useCallback(
    (option: SelectOption<PaikallinenKoodi>) => {
      const key = option.value && koodiviiteId(option.value)
      if (key) {
        removeKurssi(key)
      }
    },
    [removeKurssi]
  )

  return (
    <Modal>
      <ModalTitle>{t('Lisää osasuoritus')}</ModalTitle>
      <ModalBody>
        {state.tunniste.visible && (
          <label>
            {t('Osasuoritus')}
            <Select
              inlineOptions
              options={tunnisteOptions}
              value={state.tunniste.value && koodiviiteId(state.tunniste.value)}
              onChange={onTunniste}
              onRemove={onRemoveTunniste}
              testId="tunniste"
            />
          </label>
        )}
        {state.kuvaus.visible && (
          <PaikallinenKoulutusFields
            onChange={onPaikallinenKoulutus}
            initial={
              state.tunniste.value && state.kuvaus.value
                ? paikallinenKoulutus(state.tunniste.value, state.kuvaus.value)
                : undefined
            }
          />
        )}
        {state.laajuus.visible && (
          <label>
            {t('Laajuus')}
            <LaajuusOpintopisteissäEdit
              value={state.laajuus.value}
              onChange={state.laajuus.set}
              testId="laajuus"
            />
          </label>
        )}
        {state.suorituskieli.visible && (
          <label>
            {t('Suorituskieli')}
            <KoodistoSelect
              koodistoUri="kieli"
              value={state.suorituskieli.value?.koodiarvo}
              onSelect={state.suorituskieli.set}
              testId="suorituskieli"
            />
          </label>
        )}
        {state.pakollinen.visible && (
          <label>
            <Checkbox
              label={t('Pakollinen')}
              checked={!!state.pakollinen.value}
              onChange={state.pakollinen.set}
              testId="pakollinen"
            />
          </label>
        )}
      </ModalBody>
      <ModalFooter>
        <FlatButton onClick={onClose} testId="cancel">
          {t('Peruuta')}
        </FlatButton>
        <RaisedButton
          onClick={addOsasuoritus}
          disabled={!state.result}
          testId="submit"
        >
          {t('Lisää')}
        </RaisedButton>
      </ModalFooter>
    </Modal>
  )
}
