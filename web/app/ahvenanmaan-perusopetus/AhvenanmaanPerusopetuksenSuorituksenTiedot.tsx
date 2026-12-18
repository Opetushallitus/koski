import React, { useCallback } from 'react'
import { ActivePäätasonSuoritus } from '../components-v2/containers/EditorContainer'
import {
  KeyColumnedValuesRow,
  KeyValueRow,
  KeyValueTable
} from '../components-v2/containers/KeyValueTable'
import { Checkbox } from '../components-v2/controls/Checkbox'
import { DateEdit, DateView } from '../components-v2/controls/DateField'
import {
  LocalizedTextEdit,
  LocalizedTextView
} from '../components-v2/controls/LocalizedTestField'
import { TextEdit, TextView } from '../components-v2/controls/TextField'
import { FormField } from '../components-v2/forms/FormField'
import { FormModel, FormOptic } from '../components-v2/forms/FormModel'
import {
  BooleanEdit,
  BooleanView
} from '../components-v2/opiskeluoikeus/BooleanField'
import {
  KoodistoEdit,
  KoodistoView
} from '../components-v2/opiskeluoikeus/KoodistoField'
import {
  OrganisaatioEdit,
  OrganisaatioView
} from '../components-v2/opiskeluoikeus/OrganisaatioField'
import { SuorituksenVahvistusField } from '../components-v2/opiskeluoikeus/SuorituksenVahvistus'
import { TestIdText } from '../appstate/useTestId'
import { t } from '../i18n/i18n'
import {
  AhvenanmaanAikuistenPerusopetuksenOppimääränSuoritus,
  isAhvenanmaanAikuistenPerusopetuksenOppimääränSuoritus
} from '../types/fi/oph/koski/schema/AhvenanmaanAikuistenPerusopetuksenOppimaaranSuoritus'
import { AhvenanmaanPerusopetuksenOpiskeluoikeus } from '../types/fi/oph/koski/schema/AhvenanmaanPerusopetuksenOpiskeluoikeus'
import { AhvenanmaanPerusopetuksenOppimääränSuoritus } from '../types/fi/oph/koski/schema/AhvenanmaanPerusopetuksenOppimaaranSuoritus'
import {
  AhvenanmaanPerusopetuksenVuosiluokanSuoritus,
  isAhvenanmaanPerusopetuksenVuosiluokanSuoritus
} from '../types/fi/oph/koski/schema/AhvenanmaanPerusopetuksenVuosiluokanSuoritus'
import { HenkilövahvistusPaikkakunnalla } from '../types/fi/oph/koski/schema/HenkilovahvistusPaikkakunnalla'
import {
  AhvenanmaanOppimääränSuoritus,
  ahvenanmaanKoulutuksenNimi,
  isAhvenanmaanOppimääränSuoritus
} from './oppimaaranSuoritus'
import { useKoulutuksenKoodiarvoNäkyy } from '../components-v2/opiskeluoikeus/KoulutuksenKoodiarvo'

type AhvenanmaanPerusopetuksenSuorituksenTiedotProps = {
  form: FormModel<AhvenanmaanPerusopetuksenOpiskeluoikeus>
  päätasonSuoritus: ActivePäätasonSuoritus<AhvenanmaanPerusopetuksenOpiskeluoikeus>
}

export const AhvenanmaanPerusopetuksenSuorituksenTiedot: React.FC<
  AhvenanmaanPerusopetuksenSuorituksenTiedotProps
> = ({ form, päätasonSuoritus }) => {
  const koodiarvoNäkyy = useKoulutuksenKoodiarvoNäkyy()
  const path = päätasonSuoritus.path
  const suoritus = päätasonSuoritus.suoritus
  const isVuosiluokka = isAhvenanmaanPerusopetuksenVuosiluokanSuoritus(suoritus)
  const luokalleSiirtymisenTeksti = getLuokalleSiirtymisenTeksti(suoritus)

  return (
    <>
      {/* labelWidth pitää pisimmätkin nimet yhdellä rivillä ja tasaa arvot
          samaan sarakkeeseen vanhan käyttöliittymän tapaan. */}
      <KeyValueTable labelWidth={6}>
        {isVuosiluokka ? (
          <KeyColumnedValuesRow
            localizableName="Luokka-aste"
            columnSpans={{ default: [3, '*'], phone: [24, 24] }}
          >
            {[
              <TestIdText key="tunniste" id="koulutus">
                {t(suoritus.koulutusmoduuli.tunniste.nimi)}
              </TestIdText>,
              <PerusteLinkki
                key="peruste"
                diaarinumero={suoritus.koulutusmoduuli.perusteenDiaarinumero}
              />
            ]}
          </KeyColumnedValuesRow>
        ) : (
          <KeyColumnedValuesRow
            localizableName="Koulutus"
            columnSpans={
              koodiarvoNäkyy
                ? { default: [4, 2, '*'], phone: [24, 24, 24] }
                : { default: [4, '*'], phone: [24, 24] }
            }
          >
            {[
              <TestIdText key="tunniste" id="koulutus">
                {ahvenanmaanKoulutuksenNimi(suoritus)}
              </TestIdText>,
              ...(koodiarvoNäkyy
                ? [
                    <TestIdText key="koodiarvo" id="koulutuskoodi">
                      {suoritus.koulutusmoduuli.tunniste.koodiarvo}
                    </TestIdText>
                  ]
                : []),
              // Ahvenanmaan ops (ÅLp21) ei ole ePerusteissa, joten diaarinumero
              // linkitetään suoraan laroplan.ax-sivustolle (ei ePerusteet-hakua).
              <PerusteLinkki
                key="peruste"
                diaarinumero={suoritus.koulutusmoduuli.perusteenDiaarinumero}
              />
            ]}
          </KeyColumnedValuesRow>
        )}

        {/* Muut kuin oppivelvolliset erottuvat oppivelvollisista vain päätason
            suorituksen tyypillä, joka ei muuten näy käyttöliittymässä. Rivi ei
            ole muokattava kenttä: se seuraa suorituksen tyyppiä, ja koska rivi
            näytetään vain aikuisten suorituksella, arvo on aina "Kyllä". */}
        {isAhvenanmaanAikuistenPerusopetuksenOppimääränSuoritus(suoritus) && (
          <KeyValueRow localizableLabel="Perusopetus muille kuin oppivelvollisille">
            <TestIdText id="muutKuinOppivelvolliset">{t('Kyllä')}</TestIdText>
          </KeyValueRow>
        )}

        {isAhvenanmaanPerusopetuksenVuosiluokanSuoritus(suoritus) && (
          <VuosiluokanLuokkaRow form={form} path={path} />
        )}

        <KeyValueRow localizableLabel="Oppilaitos / toimipiste">
          <FormField
            form={form}
            path={path.prop('toimipiste')}
            view={OrganisaatioView}
            edit={OrganisaatioEdit}
          />
        </KeyValueRow>

        {isAhvenanmaanPerusopetuksenVuosiluokanSuoritus(suoritus) && (
          <VuosiluokanKoulutustiedot
            form={form}
            path={path}
            suoritus={suoritus}
          />
        )}

        {isAhvenanmaanOppimääränSuoritus(suoritus) && (
          <OppimääränTiedot form={form} path={path} suoritus={suoritus} />
        )}

        <KeyValueRow localizableLabel="Suorituskieli">
          <FormField
            form={form}
            path={path.prop('suorituskieli')}
            view={KoodistoView}
            edit={KoodistoEdit}
            editProps={{ koodistoUri: 'kieli' }}
            testId="suorituskieli"
          />
        </KeyValueRow>

        {isAhvenanmaanPerusopetuksenVuosiluokanSuoritus(suoritus) && (
          <VuosiluokanLisätiedot form={form} path={path} suoritus={suoritus} />
        )}

        {(form.editMode || suoritus.todistuksellaNäkyvätLisätiedot) && (
          <KeyValueRow localizableLabel="Todistuksella näkyvät lisätiedot">
            <FormField
              form={form}
              path={path.prop('todistuksellaNäkyvätLisätiedot')}
              optional
              view={LocalizedTextView}
              viewProps={{ style: { whiteSpace: 'pre-line' } }}
              edit={LocalizedTextEdit}
              editProps={{ large: true }}
              testId="todistuksellaNäkyvätLisätiedot"
            />
          </KeyValueRow>
        )}
      </KeyValueTable>

      <SuorituksenVahvistusField
        form={form}
        suoritusPath={päätasonSuoritus.path}
        organisaatio={form.state.oppilaitos}
        disableAdd={false}
        vahvistusClass={HenkilövahvistusPaikkakunnalla.className}
        statusInfo={
          luokalleSiirtymisenTeksti && (
            <TestIdText id="luokalleSiirtyminen">
              {t(luokalleSiirtymisenTeksti)}
            </TestIdText>
          )
        }
        modalBodyExtra={
          isAhvenanmaanPerusopetuksenVuosiluokanSuoritus(suoritus) && (
            <LuokalleSiirtyminenModalCheckbox
              form={form}
              path={path}
              suoritus={suoritus}
            />
          )
        }
      />
    </>
  )
}

// Ahvenanmaan perusopetuksen ops ÅLp21 (ÅLR2020/9841) ei ole ePerusteissa, joten
// diaarinumero linkitetään kovakoodatusti Ålands landskapsregeringin
// laroplan.ax-sivustolle yhteisen PerusteView-komponentin sijaan.
const AHVENANMAAN_OPS_URL = 'https://www.laroplan.ax/laroplan-grundskolan'

const PerusteLinkki: React.FC<{ diaarinumero?: string }> = ({
  diaarinumero
}) =>
  diaarinumero ? (
    <a href={AHVENANMAAN_OPS_URL} target="_blank" rel="noopener noreferrer">
      <TestIdText id="peruste.value">{diaarinumero}</TestIdText>
    </a>
  ) : (
    <TestIdText id="peruste.value">{'-'}</TestIdText>
  )

const getLuokalleSiirtymisenTeksti = (suoritus: object): string | undefined => {
  if (!isAhvenanmaanPerusopetuksenVuosiluokanSuoritus(suoritus))
    return undefined

  // Päättövuodelta ei siirrytä seuraavalle luokalle, kuten manner-Suomessa.
  if (suoritus.koulutusmoduuli.tunniste.koodiarvo === '9') {
    return suoritus.jääLuokalle ? 'Oppilas jää luokalle' : undefined
  }

  return suoritus.jääLuokalle
    ? 'Ei siirretä seuraavalle luokalle'
    : 'Siirretään seuraavalle luokalle'
}

const LuokalleSiirtyminenModalCheckbox: React.FC<{
  form: FormModel<AhvenanmaanPerusopetuksenOpiskeluoikeus>
  path: any
  suoritus: AhvenanmaanPerusopetuksenVuosiluokanSuoritus
}> = ({ form, path, suoritus }) => {
  const vuosiluokkaPath = path as unknown as FormOptic<
    AhvenanmaanPerusopetuksenOpiskeluoikeus,
    AhvenanmaanPerusopetuksenVuosiluokanSuoritus
  >
  const isYsiluokka = suoritus.koulutusmoduuli.tunniste.koodiarvo === '9'

  const onChange = useCallback(
    (siirretäänSeuraavalleLuokalle: boolean) => {
      form.updateAt(
        vuosiluokkaPath.prop('jääLuokalle'),
        () => !siirretäänSeuraavalleLuokalle
      )
    },
    [form, vuosiluokkaPath]
  )

  return isYsiluokka ? null : (
    <Checkbox
      label="Siirretään seuraavalle luokalle"
      checked={!suoritus.jääLuokalle}
      onChange={onChange}
      testId="luokalleSiirtyminen"
    />
  )
}

const VuosiluokanLuokkaRow: React.FC<{
  form: FormModel<AhvenanmaanPerusopetuksenOpiskeluoikeus>
  path: any
}> = ({ form, path }) => {
  const vuosiluokkaPath = path as unknown as FormOptic<
    AhvenanmaanPerusopetuksenOpiskeluoikeus,
    AhvenanmaanPerusopetuksenVuosiluokanSuoritus
  >
  return (
    <KeyValueRow localizableLabel="Luokka">
      <FormField
        form={form}
        path={vuosiluokkaPath.prop('luokka')}
        view={TextView}
        edit={TextEdit}
        testId="luokka"
      />
    </KeyValueRow>
  )
}

const VuosiluokanKoulutustiedot: React.FC<{
  form: FormModel<AhvenanmaanPerusopetuksenOpiskeluoikeus>
  path: any
  suoritus: AhvenanmaanPerusopetuksenVuosiluokanSuoritus
}> = ({ form, path, suoritus }) => {
  const vuosiluokkaPath = path as unknown as FormOptic<
    AhvenanmaanPerusopetuksenOpiskeluoikeus,
    AhvenanmaanPerusopetuksenVuosiluokanSuoritus
  >
  return (
    <>
      {(form.editMode || suoritus.alkamispäivä) && (
        <KeyValueRow localizableLabel="Alkamispäivä">
          <FormField
            form={form}
            path={vuosiluokkaPath.prop('alkamispäivä')}
            optional
            view={DateView}
            edit={DateEdit}
            testId="alkamispäivä"
          />
        </KeyValueRow>
      )}
      {(form.editMode || suoritus.suoritustapa) && (
        <KeyValueRow localizableLabel="Suoritustapa">
          <FormField
            form={form}
            path={vuosiluokkaPath.prop('suoritustapa')}
            optional
            view={KoodistoView}
            edit={KoodistoEdit}
            editProps={{
              koodistoUri: 'perusopetuksensuoritustapa',
              zeroValueOption: true
            }}
            testId="suoritustapa"
          />
        </KeyValueRow>
      )}
    </>
  )
}

const VuosiluokanLisätiedot: React.FC<{
  form: FormModel<AhvenanmaanPerusopetuksenOpiskeluoikeus>
  path: any
  suoritus: AhvenanmaanPerusopetuksenVuosiluokanSuoritus
}> = ({ form, path, suoritus }) => {
  const vuosiluokkaPath = path as unknown as FormOptic<
    AhvenanmaanPerusopetuksenOpiskeluoikeus,
    AhvenanmaanPerusopetuksenVuosiluokanSuoritus
  >

  if (!form.editMode && !suoritus.jääLuokalle) return null

  return (
    <KeyValueRow localizableLabel="Jää luokalle">
      <FormField
        form={form}
        path={vuosiluokkaPath.prop('jääLuokalle')}
        view={BooleanView}
        edit={BooleanEdit}
        testId="jääLuokalle"
      />
    </KeyValueRow>
  )
}

const OppimääränTiedot: React.FC<{
  form: FormModel<AhvenanmaanPerusopetuksenOpiskeluoikeus>
  path: any
  suoritus: AhvenanmaanOppimääränSuoritus
}> = ({ form, path, suoritus }) => {
  const oppimääräPath = path as unknown as FormOptic<
    AhvenanmaanPerusopetuksenOpiskeluoikeus,
    AhvenanmaanPerusopetuksenOppimääränSuoritus
  >
  const aikuistenOppimääräPath = path as unknown as FormOptic<
    AhvenanmaanPerusopetuksenOpiskeluoikeus,
    AhvenanmaanAikuistenPerusopetuksenOppimääränSuoritus
  >
  return (
    <>
      {/* Oppivelvollisilla alkamispäivä on vuosiluokkien suorituksilla. Muilla
          kuin oppivelvollisilla se on päättövaiheen alku, joka voi olla
          opiskeluoikeuden alkamispäivää myöhempi (alkuvaihe on lisätiedoissa). */}
      {isAhvenanmaanAikuistenPerusopetuksenOppimääränSuoritus(suoritus) && (
        <KeyValueRow localizableLabel="Päättövaiheen alkamispäivä">
          <FormField
            form={form}
            path={aikuistenOppimääräPath.prop('alkamispäivä')}
            optional
            view={DateView}
            edit={DateEdit}
            testId="alkamispäivä"
          />
        </KeyValueRow>
      )}
      <KeyValueRow localizableLabel="Suoritustapa">
        <FormField
          form={form}
          path={oppimääräPath.prop('suoritustapa')}
          view={KoodistoView}
          edit={KoodistoEdit}
          editProps={{ koodistoUri: 'perusopetuksensuoritustapa' }}
          testId="suoritustapa"
        />
      </KeyValueRow>
    </>
  )
}
