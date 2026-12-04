import { FormModel, FormOptic } from '../components-v2/forms/FormModel'
import {
  AmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus,
  AmisTaiAhvenanmaanOpiskeluoikeus
} from './tutkinnonOsanSuoritukset'
import { isOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus } from '../types/fi/oph/koski/schema/OsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus'
import { localize, t } from '../i18n/i18n'
import { OsasuoritusTable } from '../components-v2/opiskeluoikeus/OsasuoritusTable'
import { YhteisenTutkinnonOsanOsaAlueenSuoritusProperties } from './YhteisenTutkinnonOsanOsaAlueenSuoritusProperties'
import React, { useState } from 'react'
import { OsasuorituksenAlkamispäivä } from './OsasuorituksenAlkamispäivä'
import {
  isYhteisenTutkinnonOsanOsaAlueenSuoritus,
  YhteisenTutkinnonOsanOsaAlueenSuoritus
} from '../types/fi/oph/koski/schema/YhteisenTutkinnonOsanOsaAlueenSuoritus'
import { FormField } from '../components-v2/forms/FormField'
import {
  LaajuusEdit,
  LaajuusView
} from '../components-v2/opiskeluoikeus/LaajuusField'
import { LaajuusOsaamispisteissä } from '../types/fi/oph/koski/schema/LaajuusOsaamispisteissa'
import { append, deleteAt } from '../util/fp/arrays'
import { hasAmmatillinenArviointi } from './OsasuoritusTables'
import {
  isMuidenOpintovalmiuksiaTukevienOpintojenSuoritus,
  MuidenOpintovalmiuksiaTukevienOpintojenSuoritus
} from '../types/fi/oph/koski/schema/MuidenOpintovalmiuksiaTukevienOpintojenSuoritus'
import {
  isLukioOpintojenSuoritus,
  LukioOpintojenSuoritus
} from '../types/fi/oph/koski/schema/LukioOpintojenSuoritus'
import {
  AhvenanmaanLukioOpintojenSuoritus,
  isAhvenanmaanLukioOpintojenSuoritus
} from '../types/fi/oph/koski/schema/AhvenanmaanLukioOpintojenSuoritus'
import { AhvenanmaanPaikallinenLukionOpinto } from '../types/fi/oph/koski/schema/AhvenanmaanPaikallinenLukionOpinto'
import { isAhvenanmaanAmmatillinenOpiskeluoikeus } from '../types/fi/oph/koski/schema/AhvenanmaanAmmatillinenOpiskeluoikeus'
import {
  OsasuoritusProperty,
  OsasuoritusPropertyValue
} from '../components-v2/opiskeluoikeus/OsasuoritusProperty'
import {
  KoodistoEdit,
  KoodistoView
} from '../components-v2/opiskeluoikeus/KoodistoField'
import {
  OsaamisenTunnustusEdit,
  OsaamisenTunnustusView
} from '../components-v2/opiskeluoikeus/TunnustusField'
import { OsaamisenTunnustaminen } from '../types/fi/oph/koski/schema/OsaamisenTunnustaminen'
import { FormListField } from '../components-v2/forms/FormListField'
import {
  emptyAmmatillisenTutkinnonOsanLisätieto,
  LisätietoEdit,
  LisätietoView
} from './LisätietoField'
import { ButtonGroup } from '../components-v2/containers/ButtonGroup'
import { FlatButton } from '../components-v2/controls/FlatButton'
import {
  AmisArvosanaInTableEdit,
  AmisArvosanaInTableView,
  ArviointiEdit,
  ArviointiView,
  emptyArviointi
} from './Arviointi'
import { YhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus } from '../types/fi/oph/koski/schema/YhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus'
import { Column, ColumnRow } from '../components-v2/containers/Columns'
import { KoodistoSelect } from '../components-v2/opiskeluoikeus/KoodistoSelect'
import {
  newYhteisenOsanOsaAlueenSuoritus,
  newPaikallinenOsaAlueenSuoritus,
  NewPaikallinenOsaAlueModal
} from './YhteisenTutkinnonOsanSuoritusProperties'
import {
  Modal,
  ModalBody,
  ModalFooter,
  ModalTitle
} from '../components-v2/containers/Modal'
import { TextEdit } from '../components-v2/controls/TextField'
import { RaisedButton } from '../components-v2/controls/RaisedButton'
import { PaikallinenLukionOpinto } from '../types/fi/oph/koski/schema/PaikallinenLukionOpinto'
import { PaikallinenKoodi } from '../types/fi/oph/koski/schema/PaikallinenKoodi'
import { PaikallinenOpintovalmiuksiaTukevaOpinto } from '../types/fi/oph/koski/schema/PaikallinenOpintovalmiuksiaTukevaOpinto'
import { TestIdLayer } from '../appstate/useTestId'
import {
  LocalizedTextEdit,
  LocalizedTextView
} from '../components-v2/controls/LocalizedTestField'
import { usePeruste } from '../appstate/peruste'
import { OptionList, Select } from '../components-v2/controls/Select'

export type TutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritusPropertiesProps<
  T extends AmisTaiAhvenanmaanOpiskeluoikeus
> = {
  form: FormModel<T>
  osasuoritusPath: FormOptic<
    T,
    AmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus
  >
  osasuoritus: AmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus
}

export const TutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritusProperties =
  <T extends AmisTaiAhvenanmaanOpiskeluoikeus>({
    form,
    osasuoritusPath,
    osasuoritus
  }: TutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritusPropertiesProps<T>) => {
    return (
      <>
        <OsasuoritusTable
          editMode={form.editMode}
          rows={
            osasuoritus.osasuoritukset?.map((s, index) => {
              return {
                suoritusIndex: 1,
                osasuoritusIndex: index,
                columns: {
                  Osasuoritus: t(s.koulutusmoduuli.tunniste.nimi),
                  Laajuus: (
                    <FormField
                      form={form}
                      view={LaajuusView}
                      edit={LaajuusEdit}
                      editProps={{
                        createLaajuus: (arvo) =>
                          LaajuusOsaamispisteissä({ arvo })
                      }}
                      path={osasuoritusPath
                        .prop('osasuoritukset')
                        .valueOr([])
                        .at(index)
                        .prop('koulutusmoduuli')
                        .prop('laajuus')}
                    />
                  ),
                  Arvosana: (
                    <FormField
                      form={form}
                      view={AmisArvosanaInTableView}
                      edit={AmisArvosanaInTableEdit}
                      path={osasuoritusPath
                        .prop('osasuoritukset')
                        .valueOr([])
                        .at(index)
                        .prop('arviointi')}
                    />
                  )
                },
                content: (
                  <OsasuoritusProperties
                    form={form}
                    osasuoritusPath={osasuoritusPath
                      .prop('osasuoritukset')
                      .valueOr([])
                      .at(index)}
                    osasuoritus={s}
                    korotusSallittu={isOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
                      osasuoritus
                    )}
                  />
                ),
                expandable: true
              }
            }) || []
          }
          onRemove={(rowIndex) => {
            form.updateAt(osasuoritusPath, (os) => {
              return {
                ...os,
                osasuoritukset: deleteAt(os.osasuoritukset || [], rowIndex)
              }
            })
          }}
          completed={(rowIndex) => {
            const s = (osasuoritus.osasuoritukset || [])[rowIndex]
            if (s === undefined) {
              return undefined
            }
            return hasAmmatillinenArviointi(s)
          }}
          addNewOsasuoritusView={NewOsasuoritus}
          addNewOsasuoritusViewProps={{
            form,
            suoritusPath: osasuoritusPath
          }}
        />
      </>
    )
  }

type NewOsasuoritusProps<T extends AmisTaiAhvenanmaanOpiskeluoikeus> = {
  form: FormModel<T>
  suoritusPath: FormOptic<T, AmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus>
}

const NewOsasuoritus = <T extends AmisTaiAhvenanmaanOpiskeluoikeus>({
  form,
  suoritusPath
}: NewOsasuoritusProps<T>) => {
  return (
    <ColumnRow indent={2}>
      <Column span={6}>
        <NewYhteisenTutkinnonOsanOsaAlueenSuoritus
          form={form}
          suoritusPath={suoritusPath}
        />
      </Column>
      <Column span={4}>
        <NewLukioOpinto form={form} suoritusPath={suoritusPath} />
      </Column>
      <Column span={6}>
        <NewMuidenOpintovalmiuksiaTukevienOpintojenSuoritus
          form={form}
          suoritusPath={suoritusPath}
        />
      </Column>
    </ColumnRow>
  )
}

type NewYhteisenTutkinnonOsanOsaAlueenSuoritusProps<
  T extends AmisTaiAhvenanmaanOpiskeluoikeus
> = {
  form: FormModel<T>
  suoritusPath: FormOptic<T, AmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus>
}

const NewYhteisenTutkinnonOsanOsaAlueenSuoritus = <
  T extends AmisTaiAhvenanmaanOpiskeluoikeus
>({
  form,
  suoritusPath
}: NewYhteisenTutkinnonOsanOsaAlueenSuoritusProps<T>) => {
  const [showModal, setShowModal] = useState(false)

  return (
    <>
      <KoodistoSelect
        addNewText="Lisää tutkinnon osan osa-alue"
        koodistoUri="ammatillisenoppiaineet"
        format={(osa) => osa.koodiarvo + ' ' + t(osa.nimi)}
        onSelect={(tunniste) => {
          tunniste &&
            form.updateAt(
              suoritusPath.prop('osasuoritukset').valueOr([]),
              (a) => [...a, newYhteisenOsanOsaAlueenSuoritus(tunniste)]
            )
        }}
        testId="uusi-yhteinen-osan-osa-alue"
      />
      <FlatButton withAddIcon onClick={() => setShowModal(true)}>
        {t('Lisää paikallinen tutkinnon osan osa-alue')}
      </FlatButton>
      {showModal && (
        <NewPaikallinenOsaAlueModal
          onClose={() => setShowModal(false)}
          onSubmit={(nimi) => {
            form.updateAt(
              suoritusPath.prop('osasuoritukset').valueOr([]),
              (a) => [...a, newPaikallinenOsaAlueenSuoritus(nimi)]
            )
            setShowModal(false)
          }}
        />
      )}
    </>
  )
}

const NewLukioOpinto = <T extends AmisTaiAhvenanmaanOpiskeluoikeus>({
  form,
  suoritusPath
}: NewYhteisenTutkinnonOsanOsaAlueenSuoritusProps<T>) => {
  const [showModal, setShowModal] = useState(false)
  const lisää = (
    lukioOpinto: LukioOpintojenSuoritus | AhvenanmaanLukioOpintojenSuoritus
  ) => {
    form.updateAt(suoritusPath.prop('osasuoritukset').valueOr([]), (o) => [
      ...o,
      lukioOpinto
    ])
    setShowModal(false)
  }

  return (
    <>
      <FlatButton withAddIcon onClick={() => setShowModal(true)}>
        {t('Lisää lukio-opinto')}
      </FlatButton>
      {showModal &&
        // Ahvenanmaan lukio-opinnoilla ei ole manner-Suomen lukion perustetta
        (isAhvenanmaanAmmatillinenOpiskeluoikeus(form.state) ? (
          <NewPaikallinenOpintoModal
            title="Lisää lukio-opinto"
            onClose={() => setShowModal(false)}
            onSubmit={(nimi) => lisää(newAhvenanmaanLukioOpinto(nimi))}
          />
        ) : (
          <NewLukioOpintoModal
            onClose={() => setShowModal(false)}
            onSubmit={(nimi, peruste) => lisää(newLukioOpinto(nimi, peruste))}
          />
        ))}
    </>
  )
}

const newLukioOpinto = (
  nimi: string,
  peruste: string
): LukioOpintojenSuoritus => {
  return LukioOpintojenSuoritus({
    koulutusmoduuli: PaikallinenLukionOpinto({
      tunniste: PaikallinenKoodi({ koodiarvo: nimi, nimi: localize(nimi) }),
      kuvaus: localize(nimi),
      perusteenDiaarinumero: peruste
    })
  })
}

const newAhvenanmaanLukioOpinto = (
  nimi: string
): AhvenanmaanLukioOpintojenSuoritus =>
  AhvenanmaanLukioOpintojenSuoritus({
    koulutusmoduuli: AhvenanmaanPaikallinenLukionOpinto({
      tunniste: PaikallinenKoodi({ koodiarvo: nimi, nimi: localize(nimi) }),
      kuvaus: localize(nimi)
    })
  })

const lukioOpinnonPerusteenSuoritustyyppi = 'lukionoppiaineenoppimaara'
const aikuistenLukionPerusteet = ['OPH-2267-2019', 'OPH-2263-2019']
const ensisijaisetLukionPerusteet = [
  'OPH-1280-2017',
  '104/011/2014',
  'OPH-4958-2020'
]

type NewLukioOpintoModalProps = {
  onClose: () => void
  onSubmit: (nimi: string, peruste: string) => void
}

const NewLukioOpintoModal = ({
  onClose,
  onSubmit
}: NewLukioOpintoModalProps) => {
  const [nimi, setNimi] = useState('')
  const perusteet = usePeruste(lukioOpinnonPerusteenSuoritustyyppi)
  const perusteOptions: OptionList<string> = (perusteet || [])
    .filter((p) => !aikuistenLukionPerusteet.includes(p.koodiarvo))
    .map((p) => ({
      key: p.koodiarvo,
      label: `${p.koodiarvo} ${t(p.nimi)}`,
      value: p.koodiarvo
    }))
  const [valittuPeruste, setValittuPeruste] = useState<string>()
  const peruste =
    valittuPeruste ??
    (
      perusteOptions.find((o) => ensisijaisetLukionPerusteet.includes(o.key)) ??
      perusteOptions[0]
    )?.key

  return (
    <Modal onClose={onClose}>
      <ModalTitle>{t('Lisää lukio-opinto')}</ModalTitle>
      <ModalBody>
        <label>
          {t('Nimi')}
          <TextEdit onChange={(n) => setNimi(n ? n : '')} value={nimi} />
        </label>
        <label>
          {t('Peruste')}
          <Select
            options={perusteOptions}
            value={peruste}
            onChange={(opt) => setValittuPeruste(opt?.value)}
            testId="peruste"
          />
        </label>
      </ModalBody>
      <ModalFooter>
        <FlatButton onClick={onClose} testId="cancel">
          {t('Peruuta')}
        </FlatButton>
        <RaisedButton
          disabled={!nimi || !peruste}
          onClick={() => peruste && onSubmit(nimi, peruste)}
        >
          {t('Lisää')}
        </RaisedButton>
      </ModalFooter>
    </Modal>
  )
}

const NewMuidenOpintovalmiuksiaTukevienOpintojenSuoritus = <
  T extends AmisTaiAhvenanmaanOpiskeluoikeus
>({
  form,
  suoritusPath
}: NewOsasuoritusProps<T>) => {
  const [showModal, setShowModal] = useState(false)

  return (
    <>
      <FlatButton withAddIcon onClick={() => setShowModal(true)}>
        {t('Lisää muu opintovalmiuksia tukeva opinto')}
      </FlatButton>
      {showModal && (
        <NewPaikallinenOpintoModal
          title="Lisää muu opintovalmiuksia tukeva opinto"
          onClose={() => setShowModal(false)}
          onSubmit={(nimi) => {
            form.updateAt(
              suoritusPath.prop('osasuoritukset').valueOr([]),
              (o) => [
                ...o,
                newMuidenOpintovalmiuksiaTukevienOpintojenSuoritus(nimi)
              ]
            )
            setShowModal(false)
          }}
        />
      )}
    </>
  )
}

const newMuidenOpintovalmiuksiaTukevienOpintojenSuoritus = (
  nimi: string
): MuidenOpintovalmiuksiaTukevienOpintojenSuoritus => {
  return MuidenOpintovalmiuksiaTukevienOpintojenSuoritus({
    koulutusmoduuli: PaikallinenOpintovalmiuksiaTukevaOpinto({
      tunniste: PaikallinenKoodi({ koodiarvo: nimi, nimi: localize(nimi) }),
      kuvaus: localize(nimi)
    })
  })
}

type NewPaikallinenOpintoModalProps = {
  title: string
  onClose: () => void
  onSubmit: (nimi: string) => void
}

const NewPaikallinenOpintoModal = ({
  title,
  onClose,
  onSubmit
}: NewPaikallinenOpintoModalProps) => {
  const [nimi, setNimi] = useState('')

  return (
    <Modal onClose={onClose}>
      <ModalTitle>{t(title)}</ModalTitle>
      <ModalBody>
        <label>
          {t('Nimi')}
          <TextEdit onChange={(n) => setNimi(n ? n : '')} value={nimi} />
        </label>
      </ModalBody>
      <ModalFooter>
        <FlatButton onClick={onClose} testId="cancel">
          {t('Peruuta')}
        </FlatButton>
        <RaisedButton onClick={() => onSubmit(nimi)}>{t('Lisää')}</RaisedButton>
      </ModalFooter>
    </Modal>
  )
}

type OsasuoritusPropertiesProps<T extends AmisTaiAhvenanmaanOpiskeluoikeus> = {
  form: FormModel<T>
  osasuoritusPath: FormOptic<
    T,
    YhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus
  >
  osasuoritus: YhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus
  korotusSallittu: boolean
}

const OsasuoritusProperties = <T extends AmisTaiAhvenanmaanOpiskeluoikeus>({
  form,
  osasuoritusPath,
  osasuoritus,
  korotusSallittu
}: OsasuoritusPropertiesProps<T>) => {
  if (isYhteisenTutkinnonOsanOsaAlueenSuoritus(osasuoritus)) {
    const yhteinenPath = osasuoritusPath as unknown as FormOptic<
      T,
      YhteisenTutkinnonOsanOsaAlueenSuoritus
    >

    return (
      <YhteisenTutkinnonOsanOsaAlueenSuoritusProperties
        form={form}
        osasuoritusPath={yhteinenPath}
        osasuoritus={osasuoritus}
        korotusSallittu={korotusSallittu}
      />
    )
  } else if (isLukioTaiMuuOsasuoritus(osasuoritus)) {
    const lukioTaiMuuPath = osasuoritusPath as unknown as FormOptic<
      T,
      LukioTaiMuuOsasuoritus
    >

    return (
      <LukionJaMuunOsasoritusProperties
        form={form}
        osasuoritusPath={lukioTaiMuuPath}
        osasuoritus={osasuoritus}
        korotusSallittu={korotusSallittu}
      />
    )
  }

  return null
}

type LukioTaiMuuOsasuoritus =
  | LukioOpintojenSuoritus
  | AhvenanmaanLukioOpintojenSuoritus
  | MuidenOpintovalmiuksiaTukevienOpintojenSuoritus
const isLukioTaiMuuOsasuoritus = (a: unknown): a is LukioTaiMuuOsasuoritus =>
  isLukioOpintojenSuoritus(a) ||
  isAhvenanmaanLukioOpintojenSuoritus(a) ||
  isMuidenOpintovalmiuksiaTukevienOpintojenSuoritus(a)

type LukionJaMuunOsasoritusPropertiesProps<
  T extends AmisTaiAhvenanmaanOpiskeluoikeus
> = {
  form: FormModel<T>
  osasuoritusPath: FormOptic<T, LukioTaiMuuOsasuoritus>
  osasuoritus: LukioTaiMuuOsasuoritus
  korotusSallittu: boolean
}

const LukionJaMuunOsasoritusProperties = <
  T extends AmisTaiAhvenanmaanOpiskeluoikeus
>({
  form,
  osasuoritusPath,
  osasuoritus,
  korotusSallittu
}: LukionJaMuunOsasoritusPropertiesProps<T>) => {
  return (
    <>
      {osasuoritus.suorituskieli && (
        <OsasuoritusProperty label={'Suorituskieli'}>
          <OsasuoritusPropertyValue>
            <FormField
              form={form}
              view={KoodistoView}
              edit={KoodistoEdit}
              path={osasuoritusPath.prop('suorituskieli')}
              editProps={{ koodistoUri: 'kieli', zeroValueOption: true }}
            />
          </OsasuoritusPropertyValue>
        </OsasuoritusProperty>
      )}
      <OsasuoritusProperty label={'Kuvaus'}>
        <OsasuoritusPropertyValue>
          <FormField
            form={form}
            path={osasuoritusPath.prop('koulutusmoduuli').prop('kuvaus')}
            view={LocalizedTextView}
            edit={LocalizedTextEdit}
            editProps={{ large: true }}
            testId="kuvaus"
          />
        </OsasuoritusPropertyValue>
      </OsasuoritusProperty>
      <OsasuorituksenAlkamispäivä alkamispäivä={osasuoritus.alkamispäivä} />
      {(form.editMode || osasuoritus.arviointi) && (
        <OsasuoritusProperty label={'Arviointi'}>
          <OsasuoritusPropertyValue>
            <TestIdLayer id="arviointi">
              <FormListField
                removable
                form={form}
                view={ArviointiView}
                edit={ArviointiEdit}
                path={osasuoritusPath.prop('arviointi')}
              />
              {form.editMode && (
                <ButtonGroup>
                  <FlatButton
                    testId="lisää-arviointi"
                    onClick={() =>
                      form.updateAt(
                        osasuoritusPath.prop('arviointi').valueOr([]),
                        append(emptyArviointi)
                      )
                    }
                  >
                    {t('Lisää')}
                  </FlatButton>
                </ButtonGroup>
              )}
            </TestIdLayer>
          </OsasuoritusPropertyValue>
        </OsasuoritusProperty>
      )}
      {(form.editMode || osasuoritus.tunnustettu) && (
        <OsasuoritusProperty label={'Tunnustettu'}>
          <OsasuoritusPropertyValue>
            <FormField
              form={form}
              path={osasuoritusPath.prop('tunnustettu')}
              view={OsaamisenTunnustusView}
              editProps={{
                createEmptyTunnustus: () =>
                  OsaamisenTunnustaminen({ selite: localize('') })
              }}
              edit={OsaamisenTunnustusEdit}
            />
          </OsasuoritusPropertyValue>
        </OsasuoritusProperty>
      )}
      {(form.editMode || osasuoritus.lisätiedot) && (
        <OsasuoritusProperty label={'Lisätiedot'}>
          <OsasuoritusPropertyValue>
            <FormListField
              removable
              form={form}
              view={LisätietoView}
              edit={LisätietoEdit}
              path={osasuoritusPath.prop('lisätiedot')}
            />
            {form.editMode && (
              <ButtonGroup>
                <FlatButton
                  onClick={() =>
                    form.updateAt(
                      osasuoritusPath.prop('lisätiedot').valueOr([]),
                      append(emptyAmmatillisenTutkinnonOsanLisätieto)
                    )
                  }
                >
                  {t('Lisää')}
                </FlatButton>
              </ButtonGroup>
            )}
          </OsasuoritusPropertyValue>
        </OsasuoritusProperty>
      )}
      {isMuidenOpintovalmiuksiaTukevienOpintojenSuoritus(osasuoritus) &&
        ((korotusSallittu && form.editMode) ||
          osasuoritus.korotettu !== undefined) && (
          <OsasuoritusProperty label={'Korotettu suoritus'}>
            <OsasuoritusPropertyValue>
              <FormField
                form={form}
                view={KoodistoView}
                edit={KoodistoEdit}
                editProps={{
                  koodistoUri: 'ammatillisensuorituksenkorotus',
                  zeroValueOption: true
                }}
                path={(
                  osasuoritusPath as FormOptic<
                    T,
                    MuidenOpintovalmiuksiaTukevienOpintojenSuoritus
                  >
                ).prop('korotettu')}
              />
            </OsasuoritusPropertyValue>
          </OsasuoritusProperty>
        )}
    </>
  )
}
