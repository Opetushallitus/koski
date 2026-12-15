import { NonEmptyArray } from 'fp-ts/lib/NonEmptyArray'
import React, { useCallback, useEffect, useMemo, useState } from 'react'
import { TestIdLayer, TestIdRoot, useTestId } from '../../appstate/useTestId'
import { localize, t } from '../../i18n/i18n'
import { LocalizedString } from '../../types/fi/oph/koski/schema/LocalizedString'
import { Opiskeluoikeus } from '../../types/fi/oph/koski/schema/Opiskeluoikeus'
import { Suoritus } from '../../types/fi/oph/koski/schema/Suoritus'
import { saveOpiskeluoikeus } from '../../util/koskiApi'
import {
  PäätasonSuoritusOf,
  getOpiskeluoikeusOid,
  mergeOpiskeluoikeusVersionumeroAndRefetch
} from '../../util/opiskeluoikeus'
import { päätasonSuoritusPath } from '../../util/optics'
import { OpiskeluoikeusjaksoOf } from '../../util/schema'
import { ClassOf, ItemOf } from '../../util/types'
import { useConfirmUnload } from '../../util/useConfirmUnload'
import { CommonPropsWithChildren, common } from '../CommonProps'
import { Tab, Tabs } from '../controls/Tabs'
import { FormField } from '../forms/FormField'
import { FormModel, FormOptic } from '../forms/FormModel'
import { ValidationError } from '../forms/validator'
import { Spacer } from '../layout/Spacer'
import { Snackbar } from '../messages/Snackbar'
import { EditBar } from '../opiskeluoikeus/EditBar'
import {
  OpiskeluoikeudenTilaEdit,
  OpiskeluoikeudenTilaView
} from '../opiskeluoikeus/OpiskeluoikeudenTila'
import { OpiskeluoikeusEditToolbar } from '../opiskeluoikeus/OpiskeluoikeusEditToolbar'
import { OrganisaatiohistoriaView } from '../opiskeluoikeus/OrganisaatiohistoriaView'
import { UusiOpiskeluoikeusjakso } from '../opiskeluoikeus/UusiOpiskeluoikeudenTilaModal'
import { CHARCODE_ADD, Icon } from '../texts/Icon'
import { Trans } from '../texts/Trans'
import { isEmptyModelObject } from '../../util/objects'
import { PathToken } from '../../util/laxModify'
import { useVirkailijaUser } from '../../appstate/user'
import { aloitaUudenKäyttöliittymänMuokkaus } from '../../appstate/sivunTila'

export type EditorContainerProps<T extends Opiskeluoikeus> =
  CommonPropsWithChildren<{
    form: FormModel<T>
    oppijaOid: string
    invalidatable: boolean
    suoritusIndex: number
    onChangeSuoritus: (suoritusIndex: number) => void
    testId: string
    createOpiskeluoikeusjakso: (
      seed: UusiOpiskeluoikeusjakso<OpiskeluoikeusjaksoOf<T['tila']>>
    ) => OpiskeluoikeusjaksoOf<T['tila']> | NonEmptyArray<ValidationError>
    suorituksenNimi?: (suoritus: ItemOf<T['suoritukset']>) => LocalizedString
    /**
     * Jos opiskeluoikeuden tila voi olla useampaa kuin yhtä tyyppiä, tätä funktiota käytetään oikeanlaisen luokan määrittämiseen.
     */
    opiskeluoikeusJaksoClassName?: ClassOf<OpiskeluoikeusjaksoOf<T['tila']>>
    suorituksenLisäys?: string | LocalizedString
    onCreateSuoritus?: () => void
    suorituksetVahvistettu?: boolean
    additionalOpiskeluoikeusFields?: React.FC<any>
    lisätiedotContainer?: React.FC<any>
    opiskeluoikeudenTilaEditor?: React.ReactNode
    /**
     * Kansalaiselta piilotetaan koko työkalurivi, koska siinä ei ole hänelle
     * muuta kuin voimassaoloaika. Virkailijalle painikkeet näytetään aina.
     */
    hideOpiskeluoikeusVoimassaoloaika?: 'kansalaiselta' | 'kaikilta'
  }>

export type ActivePäätasonSuoritus<
  T extends Opiskeluoikeus,
  S extends PäätasonSuoritusOf<T> = PäätasonSuoritusOf<T>
> = {
  index: number
  path: FormOptic<T, S>
  pathTokens: PathToken[]
  suoritus: S
  testId: string
}

export const EditorContainer = <T extends Opiskeluoikeus>(
  props: EditorContainerProps<T>
) => {
  const virkailija = useVirkailijaUser()
  const opiskeluoikeusOid = getOpiskeluoikeusOid(props.form.state)
  useConfirmUnload(
    props.form.editMode && props.form.hasChanged,
    `opiskeluoikeus:${opiskeluoikeusOid}`
  )
  useEffect(() => {
    if (props.form.editMode && opiskeluoikeusOid) {
      return aloitaUudenKäyttöliittymänMuokkaus(opiskeluoikeusOid)
    }
  }, [props.form.editMode, opiskeluoikeusOid])

  const opiskeluoikeudenTilaPath = useMemo(
    () => props.form.root.prop('tila'),
    [props.form]
  )

  const opiskeluoikeudenOrganisaatiohistoriaPath = useMemo(
    // @ts-expect-error
    () => props.form.root.prop('organisaatiohistoria').optional(),
    [props.form]
  )

  const hasOrganisaatiohistoria =
    virkailija !== null &&
    'organisaatiohistoria' in props.form.state &&
    Array.isArray(props.form.state.organisaatiohistoria) &&
    props.form.state.organisaatiohistoria.length > 0

  const [lisatiedotOpen, setLisatiedotOpen] = useState(true)
  const onSave = useCallback(() => {
    props.form.save(
      saveOpiskeluoikeus(props.oppijaOid),
      mergeOpiskeluoikeusVersionumeroAndRefetch
    )
  }, [props.form, props.oppijaOid])

  const suorituksetVahvistettu =
    props.suorituksetVahvistettu !== undefined
      ? props.suorituksetVahvistettu
      : props.form.state.suoritukset
          .map((s) => Boolean(s.vahvistus))
          .every((s) => s)

  const { suoritusIndex } = props
  const changeSuoritusTab = useCallback(
    (index: number) => {
      if (index < 0) {
        props.onCreateSuoritus?.()
      } else {
        props.onChangeSuoritus(index)
      }
    },
    [props]
  )

  const suoritusTabs: Tab<number>[] = useMemo(
    () => [
      ...props.form.state.suoritukset.map((s, i) => ({
        key: i,
        label: props.suorituksenNimi?.(s) || defaultSuorituksenNimi(s),
        testId: `suoritukset.${i}.tab`
      })),
      ...(props.suorituksenLisäys &&
      props.form.editMode &&
      props.onCreateSuoritus
        ? [
            {
              key: -1,
              label: props.suorituksenLisäys,
              display: (
                <>
                  <Icon
                    charCode={CHARCODE_ADD}
                    className="EditorContainer__addIcon"
                  />{' '}
                  {t(props.suorituksenLisäys)}
                </>
              ),
              testId: `suoritukset.addNew`
            }
          ]
        : [])
    ],
    [props]
  )

  const {
    lisätiedotContainer: LisätiedotContainer,
    additionalOpiskeluoikeusFields: AdditionalOpiskeluoikeusFields
  } = props

  return (
    <article {...common(props, ['EditorContainer'])}>
      <TestIdLayer id="opiskeluoikeus">
        {(!props.hideOpiskeluoikeusVoimassaoloaika || virkailija) && (
          <>
            <OpiskeluoikeusEditToolbar
              opiskeluoikeus={props.form.state}
              editMode={props.form.editMode}
              invalidatable={props.invalidatable}
              onStartEdit={props.form.startEdit}
              hideVoimassaoloaika={
                props.hideOpiskeluoikeusVoimassaoloaika === 'kaikilta'
              }
            />
            {props.hideOpiskeluoikeusVoimassaoloaika !== 'kaikilta' && (
              <Spacer />
            )}
          </>
        )}

        {AdditionalOpiskeluoikeusFields && (
          <AdditionalOpiskeluoikeusFields form={props.form} />
        )}
        {props.opiskeluoikeudenTilaEditor || (
          <>
            <FormField
              form={props.form}
              path={opiskeluoikeudenTilaPath}
              view={OpiskeluoikeudenTilaView}
              edit={OpiskeluoikeudenTilaEdit}
              editProps={{
                enableValmistuminen: suorituksetVahvistettu,
                createJakso: props.createOpiskeluoikeusjakso,
                opiskeluoikeusJaksoClassName: props.opiskeluoikeusJaksoClassName
              }}
            />
            <Spacer />
          </>
        )}
        {hasOrganisaatiohistoria && (
          <>
            <FormField
              form={props.form}
              path={opiskeluoikeudenOrganisaatiohistoriaPath}
              view={OrganisaatiohistoriaView}
            />
            <Spacer />
          </>
        )}
        {LisätiedotContainer !== undefined &&
          (props.form.editMode ||
            ('lisätiedot' in props.form.state &&
              !isEmptyModelObject(props.form.state.lisätiedot))) && (
            <>
              <LisätiedotToggle
                open={lisatiedotOpen}
                onToggle={() => setLisatiedotOpen((prev) => !prev)}
              />
              {lisatiedotOpen && (
                <TestIdLayer id="lisätiedot">
                  <div className="EditorContainer__lisatiedot">
                    <LisätiedotContainer form={props.form} />
                  </div>
                </TestIdLayer>
              )}
              <Spacer />
            </>
          )}
      </TestIdLayer>

      <h2>
        <Trans>{'Suoritukset'}</Trans>
      </h2>

      <TestIdLayer id="suoritusTabs">
        <Tabs
          tabs={suoritusTabs}
          active={suoritusIndex}
          onSelect={changeSuoritusTab}
        />
      </TestIdLayer>

      <Spacer />

      <TestIdLayer id={props.testId}>
        <div key={suoritusIndex}>{props.children}</div>
      </TestIdLayer>

      <TestIdLayer id="opiskeluoikeus">
        <EditBar form={props.form} onSave={onSave} />
        {props.form.isSaved && (
          <TestIdLayer id="saved">
            <Snackbar>{t('Tallennettu')}</Snackbar>
          </TestIdLayer>
        )}
      </TestIdLayer>
    </article>
  )
}

export const usePäätasonSuoritus = <T extends Opiskeluoikeus>(
  form: FormModel<T>,
  initialIndex = 0
): [ActivePäätasonSuoritus<T>, (suoritusIndex: number) => void] => {
  const [index, setIndex] = useState(initialIndex)
  const state = useMemo(() => {
    // Muokkausten peruminen voi poistaa suorituksia, jolloin talletettu indeksi
    // jää listan ulkopuolelle: aiemmin `suoritus` oli tuolloin undefined ja
    // editorikomponentit kaatuivat valkoiseen ruutuun. Rajataan indeksi
    // olemassa olevaan suoritukseen. Kun indeksi on listan sisällä - eli aina
    // muutoin - arvo on sama kuin ennen.
    const safeIndex = Math.min(
      index,
      Math.max(0, form.state.suoritukset.length - 1)
    )
    return {
      index: safeIndex,
      suoritus: form.state.suoritukset[safeIndex],
      path: päätasonSuoritusPath(safeIndex),
      pathTokens: ['suoritukset', safeIndex],
      testId: `suoritukset.${safeIndex}`
    }
  }, [form.state.suoritukset, index])
  return [state, setIndex]
}

const LisätiedotToggle: React.FC<{
  open: boolean
  onToggle: () => void
}> = ({ open, onToggle }) => {
  const testId = useTestId('lisätiedotButton')
  return (
    <a
      className={`expandable${open ? ' open' : ''}`}
      role="button"
      data-testid={testId}
      onClick={(e) => {
        e.preventDefault()
        onToggle()
      }}
    >
      <Trans>{'Lisätiedot'}</Trans>
    </a>
  )
}

const defaultSuorituksenNimi = (s: Suoritus): LocalizedString =>
  s.tyyppi.nimi || localize(s.tyyppi.koodiarvo)

export const hasPäätasonsuoritusOf = <T extends Opiskeluoikeus, S>(
  guard: (s: any) => s is S,
  pts: ActivePäätasonSuoritus<T>
): pts is ActivePäätasonSuoritus<T> &
  ActivePäätasonSuoritus<T, Extract<PäätasonSuoritusOf<T>, S>> =>
  guard(pts.suoritus)
