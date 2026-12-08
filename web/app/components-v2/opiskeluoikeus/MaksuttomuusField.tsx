import React from 'react'
import { PäivämääräväliView } from './PaivamaaravaliView'
import { TestIdLayer, TestIdText } from '../../appstate/useTestId'
import { Maksuttomuus } from '../../types/fi/oph/koski/schema/Maksuttomuus'
import { CommonProps } from '../CommonProps'
import { Checkbox } from '../controls/Checkbox'
import { DateInput } from '../controls/DateInput'
import { hasErrorInField } from '../forms/validator'
import { FieldEditorProps, FieldViewerProps } from '../forms/FormField'
import { t } from '../../i18n/i18n'
import { EmptyObject } from '../../util/objects'

export type MaksuttomuusViewProps = CommonProps<
  FieldViewerProps<Maksuttomuus | undefined, EmptyObject>
>

export const MaksuttomuusView: React.FC<MaksuttomuusViewProps> = ({
  value
}) => {
  return (
    <div>
      <PäivämääräväliView alku={value?.alku} loppu={value?.loppu} />{' '}
      <TestIdText id="maksuton">
        {value?.maksuton ? t('Maksuton') : t('Maksullinen')}
      </TestIdText>
    </div>
  )
}

export type MaksuttomuusEditProps = CommonProps<
  FieldEditorProps<Maksuttomuus, EmptyObject>
>

export const emptyMaksuttomuuus = Maksuttomuus({
  maksuton: false,
  alku: ''
})

export const MaksuttomuusEdit: React.FC<MaksuttomuusEditProps> = ({
  value,
  onChange,
  errors
}) => {
  const setAlku = (alku?: string, rawAlku?: string) => {
    onChange({ ...emptyMaksuttomuuus, ...value, alku: alku ?? rawAlku ?? '' })
  }

  const setMaksuton = (maksuton: boolean) => {
    onChange({ ...emptyMaksuttomuuus, ...value, maksuton })
  }

  return (
    <TestIdLayer id="maksuttomuus">
      <div className="AikajaksoEdit">
        <DateInput
          value={value?.alku}
          onChange={setAlku}
          hasErrors={hasErrorInField(errors, 'alku')}
          testId="alku"
        />
        <Checkbox
          checked={value?.maksuton || false}
          onChange={setMaksuton}
          label="Maksuton"
          testId="maksuton"
        />
      </div>
    </TestIdLayer>
  )
}
