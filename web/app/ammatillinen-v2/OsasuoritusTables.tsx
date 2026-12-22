import React, { ReactNode, useCallback, useState } from 'react'
import {
  FormModel,
  FormOptic,
  getValue
} from '../components-v2/forms/FormModel'
import {
  OsasuoritusRowData,
  OsasuoritusTable
} from '../components-v2/opiskeluoikeus/OsasuoritusTable'
import { finnish, t } from '../i18n/i18n'
import {
  AmmatillinenArviointi,
  isAmmatillinenArviointi
} from '../types/fi/oph/koski/schema/AmmatillinenArviointi'
import { Finnish } from '../types/fi/oph/koski/schema/Finnish'
import {
  AmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus,
  AmisKorkeakouluopintoSuoritus,
  AmisMuunTutkinnonOsanSuoritus,
  AmisTaiAhvenanmaanOpiskeluoikeus,
  AmisTutkinnonOsanSuoritus,
  AmisTutkinnonSuoritus,
  AmisYhteisenTutkinnonOsanSuoritus,
  isAmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus,
  isAmisKorkeakouluopintoSuoritus,
  isAmisMuunTutkinnonOsanSuoritus,
  isAmisYhteisenTutkinnonOsanSuoritus,
  isKokoTutkinnonSuoritus,
  newJatkoOpintovalmiuksiaTukevienOpintojenSuoritus,
  newKorkeakouluopintoSuoritus,
  newMuunTutkinnonOsanSuoritus,
  newYhteisenTutkinnonOsanSuoritus,
  tutkintoKentänNimi
} from './tutkinnonOsanSuoritukset'
import { MuunTutkinnonOsanSuoritusProperties } from './MuunTutkinnonOsanSuoritusProperties'
import { YhteisenTutkinnonOsanSuoritusProperties } from './YhteisenTutkinnonOsanSuoritusProperties'
import { TutkinnonOsanKorkeakouluopintoSuoritusProperties } from './TutkinnonOsanKorkeakouluopintoSuoritusProperties'
import { TutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritusProperties } from './TutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritusProperties'
import { FormField } from '../components-v2/forms/FormField'
import {
  LaajuusEdit,
  LaajuusView
} from '../components-v2/opiskeluoikeus/LaajuusField'
import { LaajuusOsaamispisteissä } from '../types/fi/oph/koski/schema/LaajuusOsaamispisteissa'
import { KoodistoSelect } from '../components-v2/opiskeluoikeus/KoodistoSelect'
import { YhteinenTutkinnonOsa } from '../types/fi/oph/koski/schema/YhteinenTutkinnonOsa'
import { deleteAt } from '../util/fp/arrays'
import { Koodistokoodiviite } from '../types/fi/oph/koski/schema/Koodistokoodiviite'
import {
  Modal,
  ModalBody,
  ModalFooter,
  ModalTitle
} from '../components-v2/containers/Modal'
import { FlatButton } from '../components-v2/controls/FlatButton'
import { ButtonGroup } from '../components-v2/containers/ButtonGroup'
import { Column, ColumnRow } from '../components-v2/containers/Columns'
import { PaikallinenTutkinnonOsa } from '../types/fi/oph/koski/schema/PaikallinenTutkinnonOsa'
import { PaikallinenKoodi } from '../types/fi/oph/koski/schema/PaikallinenKoodi'
import { useKoodisto } from '../appstate/koodisto'
import { KoodiarvotOf } from '../util/koodisto'
import { TextEdit } from '../components-v2/controls/TextField'
import { RaisedButton } from '../components-v2/controls/RaisedButton'
import { MuuValtakunnallinenTutkinnonOsa } from '../types/fi/oph/koski/schema/MuuValtakunnallinenTutkinnonOsa'
import { useTutkinnonOsaRyhmät } from './useTutkinnonOsaRyhmät'
import { useTutkinnonOsat } from './useTutkinnonOsat'
import { AmisArvosanaInTableEdit, AmisArvosanaInTableView } from './Arviointi'
import { tutkintoKey, useTutkinnot } from './useTutkinnot'
import { DialogSelect } from '../uusiopiskeluoikeus/components/DialogSelect'
import { TutkintoPeruste } from '../types/fi/oph/koski/tutkinto/TutkintoPeruste'
import { AmmatillinenTutkintoKoulutus } from '../types/fi/oph/koski/schema/AmmatillinenTutkintoKoulutus'
import { Spacer } from '../components-v2/layout/Spacer'
import { TutkinnonOsanLaajuus } from '../types/fi/oph/koski/tutkinto/TutkinnonOsanLaajuus'
import {
  TutkinnonOsaRyhmänLaajuus,
  useTutkinnonOsaRyhmienLaajuudet
} from './TutkinnonOsaRyhmänLaajuus'

interface OsasuoritusTablesProps<
  T extends AmisTaiAhvenanmaanOpiskeluoikeus,
  S extends AmisTutkinnonSuoritus
> {
  form: FormModel<T>
  oppilaitosOid?: string
  päätasonSuoritus: {
    index: number
    // S päätellään suorituksesta: polun tyyppi on kutsujalla usein kahden
    // optiikan leikkaus, josta päättely päätyisi koko unioniin.
    path: FormOptic<T, NoInfer<S>>
    suoritus: S
  }
}

type TutkinnonPäätasonSuoritus<T extends AmisTaiAhvenanmaanOpiskeluoikeus> = {
  index: number
  path: FormOptic<T, AmisTutkinnonSuoritus>
  suoritus: AmisTutkinnonSuoritus
}

export const OsasuoritusTables = <
  T extends AmisTaiAhvenanmaanOpiskeluoikeus,
  S extends AmisTutkinnonSuoritus
>({
  form,
  oppilaitosOid,
  päätasonSuoritus: pts
}: OsasuoritusTablesProps<T, S>) => {
  // Optiikka on invariantti kohteensa tyypin suhteen, joten polku tietyn
  // luokan suoritukseen ei kelpaa sellaisenaan poluksi luokkien unioniin.
  const päätasonSuoritus: TutkinnonPäätasonSuoritus<T> = {
    index: pts.index,
    suoritus: pts.suoritus,
    path: pts.path as unknown as FormOptic<T, AmisTutkinnonSuoritus>
  }
  const perusteenRyhmät = useTutkinnonOsaRyhmät(
    päätasonSuoritus.suoritus.koulutusmoduuli.perusteenDiaarinumero || '',
    päätasonSuoritus.suoritus.suoritustapa.koodiarvo
  )
  const ryhmienLaajuudet = useTutkinnonOsaRyhmienLaajuudet(
    päätasonSuoritus.suoritus.koulutusmoduuli.perusteenDiaarinumero,
    päätasonSuoritus.suoritus.suoritustapa.koodiarvo,
    perusteenRyhmät.length > 1 ? perusteenRyhmät.map((r) => r.koodiarvo) : []
  )

  // Jos perusteessa ei ole useampaa ryhmää (esim. erikoisammattitutkinto tai
  // näyttönä suoritettava perustutkinto), niputetaan kaikki osat yhteen kuten
  // vanhassa käyttöliittymässä.
  if (perusteenRyhmät.length <= 1) {
    return (
      <TableForTutkinnonOsaRyhmä
        form={form}
        oppilaitosOid={oppilaitosOid}
        päätasonSuoritus={päätasonSuoritus}
        ryhmä={'Tutkinnon osat'}
        perusteenRyhmät={perusteenRyhmät}
        ryhmienLaajuudet={ryhmienLaajuudet}
      />
    )
  }

  return (
    <>
      <TableForTutkinnonOsaRyhmä
        form={form}
        oppilaitosOid={oppilaitosOid}
        päätasonSuoritus={päätasonSuoritus}
        ryhmä="Ammatilliset tutkinnon osat"
        perusteenRyhmät={perusteenRyhmät}
        ryhmienLaajuudet={ryhmienLaajuudet}
      />
      <TableForTutkinnonOsaRyhmä
        form={form}
        oppilaitosOid={oppilaitosOid}
        päätasonSuoritus={päätasonSuoritus}
        ryhmä="Yhteiset tutkinnon osat"
        perusteenRyhmät={perusteenRyhmät}
        ryhmienLaajuudet={ryhmienLaajuudet}
        forceOpen={form.editMode}
      />
      <TableForTutkinnonOsaRyhmä
        form={form}
        oppilaitosOid={oppilaitosOid}
        päätasonSuoritus={päätasonSuoritus}
        ryhmä="Vapaasti valittavat tutkinnon osat"
        perusteenRyhmät={perusteenRyhmät}
        ryhmienLaajuudet={ryhmienLaajuudet}
      />
      <TableForTutkinnonOsaRyhmä
        form={form}
        oppilaitosOid={oppilaitosOid}
        päätasonSuoritus={päätasonSuoritus}
        ryhmä="Tutkintoa yksilöllisesti laajentavat tutkinnon osat"
        perusteenRyhmät={perusteenRyhmät}
        ryhmienLaajuudet={ryhmienLaajuudet}
      />
      <TableForTutkinnonOsaRyhmä
        form={form}
        oppilaitosOid={oppilaitosOid}
        päätasonSuoritus={päätasonSuoritus}
        ryhmä="Muut suoritukset"
        perusteenRyhmät={perusteenRyhmät}
        ryhmienLaajuudet={ryhmienLaajuudet}
      />
    </>
  )
}

interface TableProps<T extends AmisTaiAhvenanmaanOpiskeluoikeus> {
  form: FormModel<T>
  oppilaitosOid?: string
  päätasonSuoritus: TutkinnonPäätasonSuoritus<T>
  ryhmä: string
  perusteenRyhmät: Koodistokoodiviite<'tutkinnonosaryhmä'>[]
  ryhmienLaajuudet: Record<string, TutkinnonOsanLaajuus>
  forceOpen?: boolean
}

export const dummyRow = <T extends string>(
  ryhmä: T
): OsasuoritusRowData<T | 'Laajuus' | 'Arvosana'> => {
  const columns: Partial<Record<'Laajuus' | 'Arvosana' | T, ReactNode>> = {}
  columns[ryhmä] = null
  columns.Laajuus = null
  columns.Arvosana = null

  return {
    suoritusIndex: 0,
    osasuoritusIndex: 0,
    expandable: false,
    removable: false,
    columns
  }
}

const TableForTutkinnonOsaRyhmä = <T extends AmisTaiAhvenanmaanOpiskeluoikeus>({
  form,
  oppilaitosOid,
  päätasonSuoritus,
  ryhmä,
  perusteenRyhmät,
  ryhmienLaajuudet,
  forceOpen
}: TableProps<T>) => {
  const originalIndexMap: Record<number, number> = {}

  const matchFilter = (s: AmisTutkinnonOsanSuoritus) =>
    (s.tutkinnonOsanRyhmä?.nimi as Finnish | undefined)?.fi === ryhmä ||
    ryhmä === 'Tutkinnon osat' ||
    (s.tutkinnonOsanRyhmä === undefined && ryhmä === 'Muut suoritukset')

  const rows = päätasonSuoritus.suoritus.osasuoritukset
    ?.map((s, originalIndex) => ({ s, originalIndex }))
    .filter(({ s }) => matchFilter(s))
    .map(({ s, originalIndex }, rowIndex) => {
      originalIndexMap[rowIndex] = originalIndex
      return tutkinnonOsatToTableRow({
        suoritusIndex: päätasonSuoritus.index,
        osasuoritusIndex: originalIndex,
        suoritusPath: päätasonSuoritus.path,
        form,
        level: 0,
        tutkinnonOsaRyhmä: ryhmä
      })
    })

  const perusteenRyhmä = perusteenRyhmät.find(
    (r) => (r.nimi as Finnish).fi === ryhmä
  )
  const ryhmäPerusteessa =
    perusteenRyhmä !== undefined || ryhmä === 'Tutkinnon osat'

  if (!ryhmäPerusteessa && (!rows || rows.length === 0)) {
    return null
  }

  const ryhmänOsasuoritukset = (
    päätasonSuoritus.suoritus.osasuoritukset || []
  ).filter(matchFilter) as AmisTutkinnonOsanSuoritus[]

  return (
    <>
      <OsasuoritusTable
        editMode={form.editMode}
        forceOpen={forceOpen}
        rows={
          (!rows || rows?.length === 0) && form.editMode
            ? [dummyRow(ryhmä)] // Saadaan headeri näkymään editointimoodissa kun osasuorituksia ei ole
            : rows || []
        }
        addNewOsasuoritusView={NewAmisOsasuoritus}
        addNewOsasuoritusViewProps={{
          form,
          oppilaitosOid,
          ryhmä,
          suoritusPath: päätasonSuoritus.path
        }}
        onRemove={(rowIndex) =>
          form.updateAt(
            päätasonSuoritus.path,
            (pts) =>
              ({
                ...pts,
                osasuoritukset: deleteAt<AmisTutkinnonOsanSuoritus>(
                  pts.osasuoritukset || [],
                  originalIndexMap[rowIndex]
                )
              }) as AmisTutkinnonSuoritus
          )
        }
        completed={(rowIndex) => {
          const osasuoritus = (päätasonSuoritus.suoritus.osasuoritukset || [])[
            originalIndexMap[rowIndex]
          ]
          if (
            osasuoritus === undefined ||
            isAmisKorkeakouluopintoSuoritus(osasuoritus) ||
            isAmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(osasuoritus)
          ) {
            // Näiden tyyppien tila tulee niiden alaosasuorituksista, ei
            // ylätason arvioinnista, joten päärivillä ei näytetä
            // valmis/kesken-merkkiä.
            return undefined
          }
          return hasAmmatillinenArviointi(osasuoritus)
        }}
      />
      {(form.editMode || ryhmänOsasuoritukset.length > 0) && (
        <>
          <TutkinnonOsaRyhmänLaajuus
            suoritukset={ryhmänOsasuoritukset}
            laajuus={
              perusteenRyhmä && ryhmienLaajuudet[perusteenRyhmä.koodiarvo]
            }
            testId={
              ryhmä === 'Tutkinnon osat'
                ? 'yhteensa'
                : `yhteensa.${perusteenRyhmä?.koodiarvo || 'muut'}`
            }
          />
          <Spacer />
        </>
      )}
    </>
  )
}

interface OsasuoritusToTableRowParams<
  T extends AmisTaiAhvenanmaanOpiskeluoikeus,
  R extends string
> {
  suoritusIndex: number
  osasuoritusIndex: number
  suoritusPath: FormOptic<T, AmisTutkinnonSuoritus>
  form: FormModel<T>
  level: number
  tutkinnonOsaRyhmä: R
}

const tutkinnonOsatToTableRow = <
  T extends AmisTaiAhvenanmaanOpiskeluoikeus,
  R extends string
>({
  suoritusIndex,
  osasuoritusIndex,
  suoritusPath,
  form,
  level,
  tutkinnonOsaRyhmä
}: OsasuoritusToTableRowParams<T, R>): OsasuoritusRowData<
  R | 'Laajuus' | 'Arvosana'
> => {
  const osasuoritusPath = suoritusPath
    .prop('osasuoritukset')
    .optional()
    .at(osasuoritusIndex)
  const osasuoritus = getValue(osasuoritusPath)(form.state)

  const columns: Partial<Record<'Laajuus' | 'Arvosana' | R, ReactNode>> = {}

  columns[tutkinnonOsaRyhmä] = (
    <>{t(osasuoritus?.koulutusmoduuli.tunniste.nimi)}</>
  )

  // Näille laajuutta ei yleensä tallenneta, vaan se lasketaan osasuorituksista,
  // joten ajatusviiva näyttäisi virheellisesti puuttuvalta tiedolta.
  const piilotaTyhjäLaajuus =
    !form.editMode &&
    (isAmisKorkeakouluopintoSuoritus(osasuoritus) ||
      isAmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(osasuoritus)) &&
    osasuoritus.koulutusmoduuli.laajuus === undefined

  columns.Laajuus = piilotaTyhjäLaajuus ? null : (
    <FormField
      form={form}
      view={LaajuusView}
      edit={LaajuusEdit}
      editProps={{
        createLaajuus: (arvo) => LaajuusOsaamispisteissä({ arvo })
      }}
      path={osasuoritusPath.prop('koulutusmoduuli').prop('laajuus')}
    />
  )

  if (
    isAmisYhteisenTutkinnonOsanSuoritus(osasuoritus) ||
    isAmisMuunTutkinnonOsanSuoritus(osasuoritus)
  ) {
    columns.Arvosana = (
      <FormField
        form={form}
        view={AmisArvosanaInTableView}
        edit={AmisArvosanaInTableEdit}
        path={(osasuoritusPath as FormOptic<T, any>).prop('arviointi')}
      />
    )
  } else {
    columns.Arvosana = null
  }

  const perusteenDiaarinumero = getValue(suoritusPath)(form.state)
    ?.koulutusmoduuli.perusteenDiaarinumero

  const content =
    osasuoritus &&
    OsasuoritusProperties({
      form,
      osasuoritus,
      osasuoritusPath,
      perusteenDiaarinumero
    })

  return {
    suoritusIndex,
    osasuoritusIndex,
    expandable: true,
    columns,
    content
  }
}

type WithArviointi = {
  arviointi: AmmatillinenArviointi[]
}

export const hasAmmatillinenArviointi = (
  suoritus: unknown
): suoritus is WithArviointi => {
  const arviointi = (suoritus as any)?.arviointi
  return Array.isArray(arviointi) && isAmmatillinenArviointi(arviointi[0])
}

export type YhteisenTutkinnonOsatTunniste = YhteinenTutkinnonOsa['tunniste']

// Tyypitys pakottaa listaan täsmälleen YhteinenTutkinnonOsa-luokan koodiarvot
const yhteisetKoodiarvot: Record<
  KoodiarvotOf<YhteisenTutkinnonOsatTunniste>,
  true
> = {
  '101053': true,
  '101054': true,
  '101055': true,
  '101056': true,
  '106727': true,
  '106728': true,
  '106729': true,
  '108356': true,
  '108357': true,
  '108358': true,
  '400012': true,
  '400013': true,
  '400014': true,
  '600001': true,
  '600002': true
}

export const yhteisenTutkinnonOsat = Object.keys(yhteisetKoodiarvot)

// Osasuorituksen luokka riippuu päätason suorituksesta (koko tutkinto vai
// tutkinnon osa/osia), joten uusi osasuoritus luodaan päivitettävän päätason
// suorituksen perusteella.
const lisääOsasuoritus = <T extends AmisTaiAhvenanmaanOpiskeluoikeus>(
  form: FormModel<T>,
  suoritusPath: FormOptic<T, AmisTutkinnonSuoritus>,
  uusiOsasuoritus: (
    päätasonSuoritus: AmisTutkinnonSuoritus
  ) => AmisTutkinnonOsanSuoritus
) =>
  form.updateAt(
    suoritusPath,
    (pts) =>
      ({
        ...pts,
        osasuoritukset: [...(pts.osasuoritukset || []), uusiOsasuoritus(pts)]
      }) as AmisTutkinnonSuoritus
  )

const newYhteinenTutkinnonOsa = (
  päätasonSuoritus: AmisTutkinnonSuoritus,
  tunniste: YhteisenTutkinnonOsatTunniste
) => {
  return newYhteisenTutkinnonOsanSuoritus(päätasonSuoritus, {
    koulutusmoduuli: YhteinenTutkinnonOsa({ tunniste, pakollinen: false }),
    tutkinnonOsanRyhmä: Koodistokoodiviite({
      koodistoUri: 'ammatillisentutkinnonosanryhma',
      koodiarvo: '2',
      nimi: finnish('Yhteiset tutkinnon osat')
    })
  })
}

type NewAmisOsasuoritusProps<T extends AmisTaiAhvenanmaanOpiskeluoikeus> = {
  form: FormModel<T>
  oppilaitosOid?: string
  ryhmä: string
  suoritusPath: FormOptic<T, AmisTutkinnonSuoritus>
}

const NewAmisOsasuoritus = <T extends AmisTaiAhvenanmaanOpiskeluoikeus>({
  form,
  oppilaitosOid,
  ryhmä,
  suoritusPath
}: NewAmisOsasuoritusProps<T>) => {
  const ryhmät = useKoodisto('ammatillisentutkinnonosanryhma')
  const ryhmäKoodi =
    (ryhmät !== null
      ? (ryhmät.find((r) => (r.koodiviite.nimi as Finnish).fi === ryhmä)
          ?.koodiviite as
          | Koodistokoodiviite<
              'ammatillisentutkinnonosanryhma',
              '1' | '3' | '4'
            >
          | undefined)
      : undefined) ||
    Koodistokoodiviite({
      koodiarvo: '1',
      koodistoUri: 'ammatillisentutkinnonosanryhma'
    }) // fallbackaa Ammatillisen tutkinnon osiin jos kuuluu "muuhun" ryhmään

  // Koko tutkinnon osille ryhmä saa olla vain ammatillisessa perustutkinnossa,
  // jonka perusteessa ryhmät ovat. Ryhmittelemättömän perusteen (esim.
  // erikoisammattitutkinto) tutkinnon osille backend ei salli ryhmää.
  const tutkinnonOsanRyhmä =
    ryhmä === 'Tutkinnon osat' &&
    isKokoTutkinnonSuoritus(getValue(suoritusPath)(form.state))
      ? undefined
      : ryhmäKoodi

  const lisättävätTutkinnonOsat = useTutkinnonOsat(
    getValue(
      suoritusPath.prop('koulutusmoduuli').prop('perusteenDiaarinumero')
    )(form.state),
    ryhmäKoodi?.koodiarvo
  )

  // Näiden memoizeaaminen parantaa KoodistoSelectin suorituskykyä huomattavasti
  const format = useCallback((osa) => osa.koodiarvo + ' ' + t(osa.nimi), [])
  const yhteisetFilter = useCallback(
    (osa) => {
      const osat = lisättävätTutkinnonOsat.osat.map((o) => o.koodiarvo)
      return osat.length === 0
        ? yhteisenTutkinnonOsat.includes(osa.koodiarvo)
        : osat.includes(osa.koodiarvo)
    },
    [lisättävätTutkinnonOsat]
  )
  // Jos peruste ei määrittele kaikkia ryhmän osia (ryhmään voi kuulua esim.
  // tutkinnon osa toisesta tutkinnosta), backend palauttaa vaihtoehdoiksi
  // kaikki perusteen tutkinnon osat, myös yhteiset. Skeema sallii yhteisen
  // tutkinnon osan ryhmäksi vain "Yhteiset tutkinnon osat", joten tästä
  // valikosta lisättynä se saisi väärän ryhmän eikä tallentuisi.
  const saaRyhmän = tutkinnonOsanRyhmä !== undefined
  const ammatillisetFilter = useCallback(
    (osa) => {
      if (saaRyhmän && yhteisenTutkinnonOsat.includes(osa.koodiarvo)) {
        return false
      }
      const osat = lisättävätTutkinnonOsat.osat.map((o) => o.koodiarvo)
      return osat.length === 0 || osat.includes(osa.koodiarvo)
    },
    [lisättävätTutkinnonOsat, saaRyhmän]
  )

  if (ryhmä === 'Yhteiset tutkinnon osat') {
    return (
      <ColumnRow>
        <Column span={10}>
          <KoodistoSelect
            addNewText={'Lisää tutkinnon osa'}
            koodistoUri="tutkinnonosat"
            format={format}
            filter={yhteisetFilter}
            onSelect={(tunniste) => {
              const yhteinenTunniste = tunniste as YhteisenTutkinnonOsatTunniste
              tunniste &&
                lisääOsasuoritus(form, suoritusPath, (pts) =>
                  newYhteinenTutkinnonOsa(pts, yhteinenTunniste)
                )
            }}
            testId="uusi-yhteinen-tutkinnonosa"
          />
        </Column>
      </ColumnRow>
    )
  }
  const osasuoritukset =
    getValue(suoritusPath.prop('osasuoritukset'))(form.state) || []
  const onReformi =
    getValue(suoritusPath.prop('suoritustapa').prop('koodiarvo'))(
      form.state
    ) === 'reformi'
  const onAmmatillisetRyhmä = tutkinnonOsanRyhmä?.koodiarvo === '1'
  const showLisääKorkeakouluopinto =
    onAmmatillisetRyhmä &&
    onReformi &&
    !osasuoritukset.some(isAmisKorkeakouluopintoSuoritus)
  const showLisääJatkoOpinto =
    onAmmatillisetRyhmä &&
    onReformi &&
    !osasuoritukset.some(isAmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus)

  return (
    <>
      <ColumnRow>
        <Column span={10}>
          <KoodistoSelect
            addNewText={'Lisää tutkinnon osa'}
            koodistoUri={'tutkinnonosat'}
            format={format}
            filter={ammatillisetFilter}
            onSelect={(osa) => {
              osa &&
                lisääOsasuoritus(form, suoritusPath, (pts) =>
                  newMuuOsa(pts, osa, tutkinnonOsanRyhmä)
                )
            }}
            testId={'uusi-muu-tutkinnonosa'}
          />
        </Column>
        <Column span={14}>
          <ButtonGroup>
            <NewPaikallinen
              form={form}
              tutkinnonOsanRyhmä={tutkinnonOsanRyhmä}
              suoritusPath={suoritusPath}
            />
            <NewToisestaTutkinnosta
              form={form}
              oppilaitosOid={oppilaitosOid}
              ryhmäKoodi={ryhmäKoodi}
              tutkinnonOsanRyhmä={tutkinnonOsanRyhmä}
              suoritusPath={suoritusPath}
            />
          </ButtonGroup>
        </Column>
      </ColumnRow>
      {showLisääKorkeakouluopinto && (
        <FlatButton
          withAddIcon
          onClick={() =>
            lisääOsasuoritus(form, suoritusPath, (pts) =>
              newKorkeakouluopintoSuoritus(pts, {
                tutkinnonOsanRyhmä: ryhmäKoodi as Koodistokoodiviite<
                  'ammatillisentutkinnonosanryhma',
                  '1'
                >
              })
            )
          }
          testId="uusi-korkeakouluopinto"
        >
          {t('Lisää korkeakouluopintoja')}
        </FlatButton>
      )}
      {showLisääJatkoOpinto && (
        <FlatButton
          withAddIcon
          onClick={() =>
            lisääOsasuoritus(form, suoritusPath, (pts) =>
              newJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(pts, {
                tutkinnonOsanRyhmä: ryhmäKoodi as Koodistokoodiviite<
                  'ammatillisentutkinnonosanryhma',
                  '1'
                >
              })
            )
          }
          testId="uusi-jatko-opintovalmiuksia"
        >
          {t(
            'Lisää yhteisten tutkinnon osien osa-alueita, lukio-opintoja tai muita jatko-opintovalmiuksia tukevia opintoja'
          )}
        </FlatButton>
      )}
    </>
  )
}

const newMuuOsa = (
  päätasonSuoritus: AmisTutkinnonSuoritus,
  osa: Koodistokoodiviite<'tutkinnonosat', string>,
  ryhmä?: Koodistokoodiviite<'ammatillisentutkinnonosanryhma', '1' | '3' | '4'>
) => {
  return newMuunTutkinnonOsanSuoritus(päätasonSuoritus, {
    koulutusmoduuli: MuuValtakunnallinenTutkinnonOsa({
      tunniste: osa,
      pakollinen: false
    }),
    tutkinnonOsanRyhmä: ryhmä
  })
}

const newPaikallinenOsa = (
  päätasonSuoritus: AmisTutkinnonSuoritus,
  osa: string,
  ryhmä?: Koodistokoodiviite<'ammatillisentutkinnonosanryhma', '1' | '3' | '4'>
): AmisMuunTutkinnonOsanSuoritus => {
  return newMuunTutkinnonOsanSuoritus(päätasonSuoritus, {
    koulutusmoduuli: PaikallinenTutkinnonOsa({
      tunniste: PaikallinenKoodi({ koodiarvo: osa, nimi: finnish(osa) }),
      kuvaus: finnish(osa),
      pakollinen: false
    }),
    tutkinnonOsanRyhmä: ryhmä
  })
}

type NewPaikallinenProps<T extends AmisTaiAhvenanmaanOpiskeluoikeus> = {
  form: FormModel<T>
  tutkinnonOsanRyhmä?: Koodistokoodiviite<
    'ammatillisentutkinnonosanryhma',
    '1' | '3' | '4'
  >
  suoritusPath: FormOptic<T, AmisTutkinnonSuoritus>
}

const NewPaikallinen = <T extends AmisTaiAhvenanmaanOpiskeluoikeus>({
  form,
  tutkinnonOsanRyhmä,
  suoritusPath
}: NewPaikallinenProps<T>) => {
  const [showModal, setShowModal] = useState(false)

  return (
    <>
      <FlatButton withAddIcon onClick={() => setShowModal(true)}>
        {t('Lisää paikallinen tutkinnon osa')}
      </FlatButton>
      {showModal && (
        <NewPaikallinenModal
          onClose={() => setShowModal(false)}
          onSubmit={(osa) => {
            lisääOsasuoritus(form, suoritusPath, (pts) =>
              newPaikallinenOsa(pts, osa, tutkinnonOsanRyhmä)
            )
            setShowModal(false)
          }}
        />
      )}
    </>
  )
}

type NewPaikallinenModalProps = {
  onClose: () => void
  onSubmit: (osa: string) => void
}

export const NewPaikallinenModal = ({
  onClose,
  onSubmit
}: NewPaikallinenModalProps) => {
  const [osa, setOsa] = useState('')

  return (
    <Modal onClose={onClose}>
      <ModalTitle>{t('Paikallisen tutkinnon osan lisäys')}</ModalTitle>
      <ModalBody>
        <label>
          {t('Tutkinnon osan nimi')}
          <TextEdit onChange={(o) => setOsa(o ? o : '')} value={osa} />
        </label>
      </ModalBody>
      <ModalFooter>
        <FlatButton onClick={onClose} testId="cancel">
          {t('Peruuta')}
        </FlatButton>
        <RaisedButton onClick={() => onSubmit(osa)}>
          {t('Lisää tutkinnon osa')}
        </RaisedButton>
      </ModalFooter>
    </Modal>
  )
}

const newMuuOsaToisestaTutkinnosta = (
  päätasonSuoritus: AmisTutkinnonSuoritus,
  tutkinto: TutkintoPeruste,
  osa: Koodistokoodiviite<'tutkinnonosat', string>,
  ryhmä?: Koodistokoodiviite<'ammatillisentutkinnonosanryhma', '1' | '3' | '4'>
): AmisMuunTutkinnonOsanSuoritus => {
  return newMuunTutkinnonOsanSuoritus(päätasonSuoritus, {
    koulutusmoduuli: MuuValtakunnallinenTutkinnonOsa({
      tunniste: osa,
      pakollinen: false
    }),
    // Backend hylkää osalle merkityn tutkinnon, jos se on sama kuin suorituksen
    // oma tutkinto.
    tutkinto:
      tutkinto.diaarinumero ===
      päätasonSuoritus.koulutusmoduuli.perusteenDiaarinumero
        ? undefined
        : AmmatillinenTutkintoKoulutus({
            tunniste: Koodistokoodiviite({
              koodiarvo: tutkinto.tutkintoKoodi,
              koodistoUri: 'koulutus'
            }),
            perusteenDiaarinumero: tutkinto.diaarinumero,
            perusteenNimi: tutkinto.nimi
          }),
    tutkinnonOsanRyhmä: ryhmä
  })
}

type NewToisestaTutkinnostaProps<T extends AmisTaiAhvenanmaanOpiskeluoikeus> = {
  form: FormModel<T>
  oppilaitosOid?: string
  ryhmäKoodi: Koodistokoodiviite<
    'ammatillisentutkinnonosanryhma',
    '1' | '3' | '4'
  >
  tutkinnonOsanRyhmä?: Koodistokoodiviite<
    'ammatillisentutkinnonosanryhma',
    '1' | '3' | '4'
  >
  suoritusPath: FormOptic<T, AmisTutkinnonSuoritus>
}

const NewToisestaTutkinnosta = <T extends AmisTaiAhvenanmaanOpiskeluoikeus>({
  form,
  oppilaitosOid,
  ryhmäKoodi,
  tutkinnonOsanRyhmä,
  suoritusPath
}: NewToisestaTutkinnostaProps<T>) => {
  const [showModal, setShowModal] = useState(false)

  return (
    <>
      <FlatButton withAddIcon onClick={() => setShowModal(true)}>
        {t('Lisää tutkinnon osa toisesta tutkinnosta')}
      </FlatButton>
      {showModal && (
        <NewToisestaTutkinnostaModal
          tutkintoLabel={tutkintoKentänNimi(form.state)}
          oppilaitosOid={oppilaitosOid}
          ryhmäKoodiArvo={ryhmäKoodi.koodiarvo}
          onClose={() => setShowModal(false)}
          onSubmit={(tutkinto, osa) => {
            lisääOsasuoritus(form, suoritusPath, (pts) =>
              newMuuOsaToisestaTutkinnosta(
                pts,
                tutkinto,
                osa,
                tutkinnonOsanRyhmä
              )
            )
            setShowModal(false)
          }}
        />
      )}
    </>
  )
}

type NewToisestaTutkinnostaModalProps = {
  tutkintoLabel: string
  oppilaitosOid?: string
  ryhmäKoodiArvo?: string
  onClose: () => void
  onSubmit: (
    tutkinto: TutkintoPeruste,
    osa: Koodistokoodiviite<'tutkinnonosat', string>
  ) => void
}

export const NewToisestaTutkinnostaModal = ({
  tutkintoLabel,
  oppilaitosOid,
  ryhmäKoodiArvo,
  onClose,
  onSubmit
}: NewToisestaTutkinnostaModalProps) => {
  const [tunniste, setTunniste] = useState<
    Koodistokoodiviite<'tutkinnonosat', string> | undefined
  >(undefined)
  const [tutkinto, setTutkinto] = useState<TutkintoPeruste | undefined>(
    undefined
  )
  const tutkinnot = useTutkinnot(oppilaitosOid)
  const lisättävätTutkinnonOsat = useTutkinnonOsat(
    tutkinto?.diaarinumero,
    ryhmäKoodiArvo
  ).osat.map((o) => o.koodiarvo)

  const format = useCallback((osa) => osa.koodiarvo + ' ' + t(osa.nimi), [])
  const ammatillisetFilter = useCallback(
    (osa) => {
      return lisättävätTutkinnonOsat.length === 0
        ? !yhteisenTutkinnonOsat.includes(osa.koodiarvo)
        : lisättävätTutkinnonOsat.includes(osa.koodiarvo) &&
            !yhteisenTutkinnonOsat.includes(osa.koodiarvo)
    },
    [lisättävätTutkinnonOsat]
  )

  return (
    <Modal onClose={onClose}>
      <ModalTitle>{t('Tutkinnon osan lisäys toisesta tutkinnosta')}</ModalTitle>
      <ModalBody>
        <label>
          {t(tutkintoLabel)}
          <DialogSelect
            options={tutkinnot.options}
            value={tutkinto && tutkintoKey(tutkinto)}
            onChange={(opt) => {
              setTutkinto(opt?.value)
              setTunniste(undefined)
            }}
            onSearch={tutkinnot.setDebounceQuery}
            testId="tutkinto"
          />
        </label>
        <Spacer />
        <KoodistoSelect
          addNewText={'Lisää tutkinnon osa'}
          koodistoUri="tutkinnonosat"
          format={format}
          value={tunniste?.koodiarvo}
          filter={ammatillisetFilter}
          zeroValueOption={lisättävätTutkinnonOsat.length === 0}
          onSelect={(osa) => osa && setTunniste(osa)}
          testId="uusi-muu-tutkinnonosa-toisesta-tutkinnosta"
        />
        <Spacer />
      </ModalBody>
      <ModalFooter>
        <FlatButton onClick={onClose} testId="cancel">
          {t('Peruuta')}
        </FlatButton>
        <RaisedButton
          disabled={tutkinto === undefined || tunniste === undefined}
          onClick={() => {
            if (tutkinto && tunniste) {
              onSubmit(tutkinto, tunniste)
            }
          }}
          testId="confirm"
        >
          {t('Lisää tutkinnon osa')}
        </RaisedButton>
      </ModalFooter>
    </Modal>
  )
}

type OsasuoritusPropertiesProps<T extends AmisTaiAhvenanmaanOpiskeluoikeus> = {
  form: FormModel<T>
  osasuoritus: AmisTutkinnonOsanSuoritus
  osasuoritusPath: FormOptic<T, AmisTutkinnonOsanSuoritus>
  perusteenDiaarinumero?: string
}

const OsasuoritusProperties = <T extends AmisTaiAhvenanmaanOpiskeluoikeus>({
  form,
  osasuoritus,
  osasuoritusPath,
  perusteenDiaarinumero
}: OsasuoritusPropertiesProps<T>) => {
  if (isAmisYhteisenTutkinnonOsanSuoritus(osasuoritus)) {
    const yhteinenPath = osasuoritusPath as unknown as FormOptic<
      T,
      AmisYhteisenTutkinnonOsanSuoritus
    >
    return (
      <YhteisenTutkinnonOsanSuoritusProperties
        form={form}
        osasuoritusPath={yhteinenPath}
        osasuoritus={osasuoritus}
        perusteenDiaarinumero={perusteenDiaarinumero}
      />
    )
  } else if (isAmisMuunTutkinnonOsanSuoritus(osasuoritus)) {
    const muunPath = osasuoritusPath as unknown as FormOptic<
      T,
      AmisMuunTutkinnonOsanSuoritus
    >
    return (
      <MuunTutkinnonOsanSuoritusProperties
        form={form}
        osasuoritusPath={muunPath}
        osasuoritus={osasuoritus}
      />
    )
  } else if (isAmisKorkeakouluopintoSuoritus(osasuoritus)) {
    const korkeakouluPath = osasuoritusPath as unknown as FormOptic<
      T,
      AmisKorkeakouluopintoSuoritus
    >
    return (
      <TutkinnonOsanKorkeakouluopintoSuoritusProperties
        form={form}
        osasuoritusPath={korkeakouluPath}
        osasuoritus={osasuoritus}
      />
    )
  } else if (
    isAmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(osasuoritus)
  ) {
    const jatkoPath = osasuoritusPath as unknown as FormOptic<
      T,
      AmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus
    >
    return (
      <TutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritusProperties
        form={form}
        osasuoritusPath={jatkoPath}
        osasuoritus={osasuoritus}
      />
    )
  }
}
