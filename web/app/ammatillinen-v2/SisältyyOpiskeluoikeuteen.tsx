import React from 'react'
import { useVirkailijaUser } from '../appstate/user'
import { FormModel } from '../components-v2/forms/FormModel'
import { AmisTaiAhvenanmaanOpiskeluoikeus } from './tutkinnonOsanSuoritukset'
import { FormField } from '../components-v2/forms/FormField'
import {
  KeyValueRow,
  KeyValueTable
} from '../components-v2/containers/KeyValueTable'
import {
  BooleanEdit,
  BooleanView
} from '../components-v2/opiskeluoikeus/BooleanField'
import { SisältyyOpiskeluoikeuteenField } from '../components-v2/opiskeluoikeus/SisaltyyOpiskeluoikeuteen'

interface SisältyyOpiskeluoikeuteenProps<
  T extends AmisTaiAhvenanmaanOpiskeluoikeus
> {
  form: FormModel<T>
}

export const SisältyyOpiskeluoikeuteen = <
  T extends AmisTaiAhvenanmaanOpiskeluoikeus
>({
  form
}: SisältyyOpiskeluoikeuteenProps<T>) => {
  const path = form.root.prop('sisältyyOpiskeluoikeuteen')
  const virkailija = useVirkailijaUser()

  return (
    <KeyValueTable editMode={form.editMode}>
      {virkailija && (
        <KeyValueRow
          localizableLabel={'Ostettu'}
          hideIfEmpty={form.state.ostettu}
        >
          <FormField
            form={form}
            view={BooleanView}
            viewProps={{ hideFalse: true }}
            edit={BooleanEdit}
            path={form.root.prop('ostettu')}
          />
        </KeyValueRow>
      )}
      <KeyValueRow localizableLabel={'Sisältyy opiskeluoikeuteen'}>
        <SisältyyOpiskeluoikeuteenField form={form} path={path} />
      </KeyValueRow>
    </KeyValueTable>
  )
}
