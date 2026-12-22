import React from 'react'
import { TestIdText } from '../appstate/useTestId'
import { FormField } from '../components-v2/forms/FormField'
import { FormModel, FormOptic } from '../components-v2/forms/FormModel'
import { KoulutuksenKoodiarvo } from '../components-v2/opiskeluoikeus/KoulutuksenKoodiarvo'
import {
  OsasuoritusProperty,
  OsasuoritusPropertyValue
} from '../components-v2/opiskeluoikeus/OsasuoritusProperty'
import { PerusteView } from '../components-v2/opiskeluoikeus/PerusteField'
import { t } from '../i18n/i18n'
import { AmmatillinenTutkintoKoulutus } from '../types/fi/oph/koski/schema/AmmatillinenTutkintoKoulutus'
import {
  AmisTaiAhvenanmaanOpiskeluoikeus,
  tutkintoKentänNimi
} from './tutkinnonOsanSuoritukset'

type TutkinnonOsanTutkintoProps<T extends AmisTaiAhvenanmaanOpiskeluoikeus> = {
  form: FormModel<T>
  path: FormOptic<T, AmmatillinenTutkintoKoulutus | undefined>
  tutkinto: AmmatillinenTutkintoKoulutus
}

export const TutkinnonOsanTutkinto = <
  T extends AmisTaiAhvenanmaanOpiskeluoikeus
>({
  form,
  path,
  tutkinto
}: TutkinnonOsanTutkintoProps<T>) => (
  <OsasuoritusProperty label={tutkintoKentänNimi(form.state)}>
    <OsasuoritusPropertyValue>
      <span className="AmmatillinenTutkinto">
        <TestIdText id="tutkintoNimi">
          {t(tutkinto.perusteenNimi || tutkinto.tunniste.nimi)}
        </TestIdText>
        <KoulutuksenKoodiarvo koodiarvo={tutkinto.tunniste.koodiarvo} />
        <FormField
          form={form}
          path={path.optional().prop('perusteenDiaarinumero')}
          view={PerusteView}
          viewProps={{ päättymispäivä: form.state.päättymispäivä }}
        />
      </span>
    </OsasuoritusPropertyValue>
  </OsasuoritusProperty>
)
