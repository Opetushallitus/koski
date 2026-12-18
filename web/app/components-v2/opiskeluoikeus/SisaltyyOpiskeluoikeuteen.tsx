import React from 'react'
import { CommonProps } from '../CommonProps'
import { Oppilaitos } from '../../types/fi/oph/koski/schema/Oppilaitos'
import { SisältäväOpiskeluoikeus } from '../../types/fi/oph/koski/schema/SisaltavaOpiskeluoikeus'
import { t } from '../../i18n/i18n'
import { EmptyObject } from '../../util/objects'
import { TextEdit } from '../controls/TextField'
import { OrganisaatioHierarkia } from '../../types/fi/oph/koski/organisaatio/OrganisaatioHierarkia'
import { OppilaitosSearch } from '../../uusiopiskeluoikeus/components/OppilaitosSearch'
import { CHARCODE_REMOVE } from '../texts/Icon'
import { IconButton } from '../controls/IconButton'
import { hasErrorInField } from '../forms/validator'
import {
  FieldEditorProps,
  FieldViewerProps,
  FormField
} from '../forms/FormField'
import { FormModel, FormOptic, getValue } from '../forms/FormModel'
import { KeyValueRow, KeyValueTable } from '../containers/KeyValueTable'
import { ButtonGroup } from '../containers/ButtonGroup'
import { FlatButton } from '../controls/FlatButton'
import { OrganisaatioView } from './OrganisaatioField'

export const emptySisältäväOpiskeluoikeus: SisältäväOpiskeluoikeus =
  SisältäväOpiskeluoikeus({
    oid: '',
    oppilaitos: Oppilaitos({ oid: '' })
  })

export const SisältyyOpiskeluoikeuteenView = <
  T extends SisältäväOpiskeluoikeus
>({
  value
}: CommonProps<FieldViewerProps<T | undefined, EmptyObject>>) => {
  return (
    <KeyValueTable>
      <KeyValueRow localizableLabel={'Oid'}>{value?.oid}</KeyValueRow>
      <KeyValueRow localizableLabel={'Oppilaitos'}>
        <OrganisaatioView value={value?.oppilaitos} />
      </KeyValueRow>
    </KeyValueTable>
  )
}

export const SisältyyOpiskeluoikeuteenEdit = ({
  value,
  onChange,
  errors
}: CommonProps<
  FieldEditorProps<SisältäväOpiskeluoikeus | undefined, EmptyObject>
>) => {
  return (
    <>
      <KeyValueTable>
        <KeyValueRow localizableLabel={'Oid'}>
          <TextEdit
            value={value?.oid}
            hasErrors={hasErrorInField(errors, 'sisältyyOpiskeluoikeuteen.oid')}
            onChange={(oid) =>
              onChange({
                ...emptySisältäväOpiskeluoikeus,
                ...value,
                oid: oid ?? ''
              })
            }
          />
        </KeyValueRow>
        <KeyValueRow localizableLabel={'Oppilaitos'}>
          <OppilaitosSearch
            value={value?.oppilaitos as OrganisaatioHierarkia | undefined}
            onChange={(org) =>
              org &&
              onChange({
                ...emptySisältäväOpiskeluoikeus,
                ...value,
                oppilaitos: Oppilaitos({ oid: org.oid, nimi: org.nimi })
              })
            }
            orgTypes={['OPPILAITOS', 'OPPISOPIMUSTOIMIPISTE']}
          />
        </KeyValueRow>
      </KeyValueTable>
      <IconButton
        charCode={CHARCODE_REMOVE}
        label={t('Poista')}
        onClick={() => onChange(undefined)}
        size="input"
      />
    </>
  )
}

export const SisältyyOpiskeluoikeuteenField = <FormState extends object>({
  form,
  path,
  testId
}: {
  form: FormModel<FormState>
  path: FormOptic<FormState, SisältäväOpiskeluoikeus | undefined>
  testId?: string
}) =>
  getValue(path)(form.state) ? (
    <FormField
      form={form}
      view={SisältyyOpiskeluoikeuteenView}
      edit={SisältyyOpiskeluoikeuteenEdit}
      path={path}
      testId={testId}
    />
  ) : form.editMode ? (
    <ButtonGroup>
      <FlatButton
        onClick={() => form.updateAt(path, () => emptySisältäväOpiskeluoikeus)}
      >
        {t('Lisää')}
      </FlatButton>
    </ButtonGroup>
  ) : null
