import * as string from 'fp-ts/string'
import React, { useContext, useEffect, useMemo, useRef } from 'react'
import {
  ApiMethodHook,
  createPreferLocalCache,
  useApiMethod,
  useMergedApiData,
  useOnApiError,
  useOnApiSuccess,
  useSafeState
} from '../../api-fetch'
import {
  katseltavaVersio,
  opiskeluoikeudenVersionumero,
  useKatseltavaVersio
} from '../../appstate/sivunTila'
import { modelData } from '../../editor/EditorModel'
import { t } from '../../i18n/i18n'
import { Contextualized } from '../../types/EditorModelContext'
import { ObjectModel } from '../../types/EditorModels'
import { Opiskeluoikeus } from '../../types/fi/oph/koski/schema/Opiskeluoikeus'
import { Oppija } from '../../types/fi/oph/koski/schema/Oppija'
import { intersects, last } from '../../util/fp/arrays'
import { getHenkilöOid } from '../../util/henkilo'
import {
  fetchOmatTiedotOppija,
  fetchOpiskeluoikeus,
  fetchOppija,
  fetchSuoritusjako
} from '../../util/koskiApi'
import {
  getOpiskeluoikeusOid,
  getVersionumero
} from '../../util/opiskeluoikeus'
import { kuunteleTallennettujaOpiskeluoikeuksia } from '../../util/tallennetutOpiskeluoikeudet'
import { OpiskeluoikeudenTyyppiOf } from '../../util/types'
import { lukionDiaarinumerot2019 } from '../../uusiopiskeluoikeus/opiskeluoikeusCreator/lukio'
import { OpiskeluoikeusEditableContext } from '../access/RequiresWriteAccess'
import { opiskeluoikeusEditors } from './uiAdapters'

export type AdaptedOpiskeluoikeusEditorProps<T extends Opiskeluoikeus> = {
  oppijaOid: string
  opiskeluoikeus: T
  invalidatable: boolean
}

export type AdaptedOpiskeluoikeusEditor<T extends Opiskeluoikeus> = React.FC<
  AdaptedOpiskeluoikeusEditorProps<T>
>

export type AdaptedOpiskeluoikeusEditorCollection = Partial<{
  [
    OO in Opiskeluoikeus as OpiskeluoikeudenTyyppiOf<OO>
  ]: AdaptedOpiskeluoikeusEditor<OO>
}>

export type UiAdapter = {
  isLoadingV2: boolean

  getOpiskeluoikeusEditor: (
    opiskeluoikeusModel: ObjectModel
  ) => AdaptedEditorElement | undefined
}

const loadingUiAdapter: UiAdapter = {
  isLoadingV2: true,
  getOpiskeluoikeusEditor: () => undefined
}

const disabledUiAdapter: UiAdapter = {
  isLoadingV2: false,
  getOpiskeluoikeusEditor: () => undefined
}

export type AdaptedEditorElement = React.ReactElement

export type OpiskeluoikeusEditorProps<T extends Opiskeluoikeus> = {
  opiskeluoikeus: T
}

type OpiskeluoikeudenTyypit = {
  tyyppi: { koodiarvo: string }
  suoritukset?: Array<{
    tyyppi: { koodiarvo: string }
    koulutusmoduuli?: object
  }>
}

const onLukion2019Peruste = (koulutusmoduuli?: {
  perusteenDiaarinumero?: string
}): boolean =>
  lukionDiaarinumerot2019.includes(koulutusmoduuli?.perusteenDiaarinumero || '')

// Päätellään koodiarvoista eikä $class-kentästä, koska vanhan käyttöliittymän
// editorimallin datassa ei ole $classia ja VirkailijaOppijaView tekee saman
// tarkistuksen sille.
export const näytetäänUudellaKäyttöliittymällä = (
  oo: OpiskeluoikeudenTyypit
): boolean => {
  const tyyppi = oo.tyyppi.koodiarvo
  const suoritustyypit = oo.suoritukset?.map((s) => s.tyyppi.koodiarvo)
  switch (tyyppi) {
    case 'ammatillinenkoulutus':
      return (
        suoritustyypit?.[0] === 'ammatillinentutkintoosittainen' ||
        (!!suoritustyypit?.length &&
          suoritustyypit.every(
            (suoritustyyppi) =>
              suoritustyyppi === 'ammatillinentutkinto' ||
              suoritustyyppi === 'nayttotutkintoonvalmistavakoulutus'
          ))
      )
    case 'perusopetus':
      return !!suoritustyypit?.every(
        (suoritustyyppi) =>
          suoritustyyppi === 'perusopetuksenvuosiluokka' ||
          suoritustyyppi === 'perusopetuksenoppimaara'
      )
    case 'lukiokoulutus':
      return (
        !!oo.suoritukset?.length &&
        oo.suoritukset.every(
          (suoritus) =>
            suoritus.tyyppi.koodiarvo === 'lukionaineopinnot' ||
            (suoritus.tyyppi.koodiarvo === 'lukionoppimaara' &&
              onLukion2019Peruste(suoritus.koulutusmoduuli))
        )
      )
    default:
      return Object.keys(opiskeluoikeusEditors).includes(tyyppi)
  }
}

// Versioidun opiskeluoikeuden data on muuttumatonta (versio N ei koskaan
// muutu), joten välimuisti voi tarjoilla aiemmin katsotun version suoraan ilman
// uutta backend-kutsua. Näin versiohistoriassa edestakaisin liikkuminen ei hae
// samaa versiota uudelleen, kuten vanhassa käyttöliittymässä (Http.cachedGet).
const opiskeluoikeusVersioCache = createPreferLocalCache(fetchOpiskeluoikeus)

const VirkailijaUiAdapterContext =
  React.createContext<UiAdapter>(disabledUiAdapter)

// Virkailijan näkymä kiinnittää Editorin uudelleen aina osoitteen muuttuessa
// (VirkailijaOppijaView: key={document.location}), esimerkiksi
// opiskeluoikeustyypin välilehteä vaihdettaessa. Adapteri luodaan sen
// yläpuolella, jotta oppijan tietoja ei haeta joka kerta uudelleen.
export const VirkailijaUiAdapterProvider: React.FC<
  React.PropsWithChildren<{ oppijaModel: ObjectModel }>
> = (props) => (
  <VirkailijaUiAdapterContext.Provider
    value={useVirkailijaUiAdapter(props.oppijaModel)}
  >
    {props.children}
  </VirkailijaUiAdapterContext.Provider>
)

export const useVirkailijaUiAdapterContext = (): UiAdapter =>
  useContext(VirkailijaUiAdapterContext)

const useVirkailijaUiAdapter = (oppijaModel: ObjectModel): UiAdapter => {
  const oppijaOid = modelData(oppijaModel, 'henkilö.oid')
  const oppijaFetch = useApiMethod(fetchOppija)
  const opiskeluoikeusFetch = useApiMethod(
    fetchOpiskeluoikeus,
    opiskeluoikeusVersioCache
  )

  const ooTyypit: string[] =
    modelData(oppijaModel, 'opiskeluoikeudet')?.map(
      (o: any) => o.tyyppi.koodiarvo
    ) || []

  const loadOppija = () => {
    oppijaFetch.call(oppijaOid)
  }

  // Versiohistorian valinta vaihtaa vain valitun opiskeluoikeuden versiota
  // (koko oppijaa ei ladata uudelleen): replaceOppijanOpiskeluoikeus yhdistää
  // versioidun opiskeluoikeuden oppijan tietoihin.
  //
  // Versiosta poistuttaessa versioitu haku tyhjennetään ja nykyinen
  // opiskeluoikeus haetaan uudelleen, koska se on voinut muuttua (esim. juuri
  // tehty tallennus) sivun avaamisen jälkeen — pelkkä alkuperäinen (mount-ajan)
  // data näyttäisi muuten vanhentuneen version. Sivun avaus ilman versiota ei
  // laukaise uudelleenhakua, koska loadOppija on jo hakenut nykyiset tiedot.
  const edellinenVersionumeroRef = useRef<string | undefined>(undefined)
  const loadValittuVersio = () => {
    const versio = katseltavaVersio()
    if (versio) {
      opiskeluoikeusFetch.call(
        versio.opiskeluoikeusOid,
        parseInt(versio.versionumero)
      )
    } else {
      opiskeluoikeusFetch.clear()
      if (edellinenVersionumeroRef.current !== undefined) {
        oppijaFetch.call(oppijaOid)
      }
    }
    edellinenVersionumeroRef.current = versio?.versionumero
  }

  const oppija = useMergedApiData(
    oppijaFetch,
    opiskeluoikeusFetch,
    replaceOppijanOpiskeluoikeus
  )

  return useUiAdapterImpl(
    ooTyypit,
    oppijaOid,
    loadOppija,
    oppija,
    loadValittuVersio
  )
}

const replaceOppijanOpiskeluoikeus = (
  oppija: Oppija,
  opiskeluoikeus: Opiskeluoikeus | null
): Oppija => {
  if (!opiskeluoikeus) {
    return oppija
  }
  const oid = getOpiskeluoikeusOid(opiskeluoikeus)
  return {
    ...oppija,
    opiskeluoikeudet: oppija.opiskeluoikeudet.map((oo) =>
      getOpiskeluoikeusOid(oo) === oid ? opiskeluoikeus : oo
    )
  }
}

export const useKansalainenUiAdapter = (
  kansalainenModel: ObjectModel & Contextualized<{ suoritusjako: boolean }>
): UiAdapter => {
  const isSuoritusjako = Boolean(kansalainenModel.context.suoritusjako)
  const suoritusjakoId = isSuoritusjako
    ? last(window.location.href.split('/'))
    : undefined

  const oppija = useApiMethod(
    isSuoritusjako ? fetchSuoritusjako : fetchOmatTiedotOppija
  )

  // Huollettavan tietoja katsottaessa haetaan huollettavan – ei kirjautuneen
  // kansalaisen – opiskeluoikeudet, jotta ne löytyvät editoreille.
  // Tyhjä oid tarkoittaa kirjautuneen kansalaisen omia tietoja.
  const katsottavaOppijaOid: string =
    modelData(kansalainenModel, 'henkilö.oid') || ''

  const ooTyypit: string[] =
    modelData(kansalainenModel, 'opiskeluoikeudet')?.flatMap(
      (oppilaitos: any) =>
        oppilaitos.opiskeluoikeudet?.map((o: any) => o.tyyppi.koodiarvo) || []
    ) || []

  const haettavaTunniste = isSuoritusjako
    ? suoritusjakoId || ''
    : katsottavaOppijaOid

  return useUiAdapterImpl(
    ooTyypit,
    haettavaTunniste,
    () => oppija.call(haettavaTunniste),
    oppija
  )
}

const useUiAdapterImpl = <T extends any[]>(
  opiskeluoikeustyypit: string[],
  // Oppijan oid tai jakolinkin tunniste: kertoo, kenen tiedot on haettu.
  haettavaTunniste: string,
  oppijaDataNeeded: () => void,
  oppija: ApiMethodHook<Oppija, T>,
  onVersionumeroChange?: () => void
): UiAdapter => {
  const [adapter, setAdapter] = useSafeState<UiAdapter>(loadingUiAdapter)
  const versio = useKatseltavaVersio()

  // Ladatun datan jälkeen tallennetut opiskeluoikeudet. Ref eikä tila, jotta
  // tallennus ei renderöi editoria uudelleen; ne otetaan käyttöön vasta, kun
  // editori seuraavan kerran kiinnitetään.
  const tallennetutRef = useRef(new Map<string, Opiskeluoikeus>())
  useEffect(
    () =>
      kuunteleTallennettujaOpiskeluoikeuksia((opiskeluoikeus) => {
        const oid = getOpiskeluoikeusOid(opiskeluoikeus)
        if (oid) {
          tallennetutRef.current.set(oid, opiskeluoikeus)
        }
      }),
    []
  )

  const v2Mode = useMemo(() => {
    const v2OpiskeluoikeusTyypit = Object.keys(opiskeluoikeusEditors)
    return intersects(string.Eq)(opiskeluoikeustyypit)(v2OpiskeluoikeusTyypit)
  }, [opiskeluoikeustyypit])

  // Haku uusitaan myös katsottavan oppijan vaihtuessa (huoltaja vaihtaa
  // huollettavaa): muuten editorit jäisivät edellisen oppijan tietojen varaan.
  useEffect(() => {
    if (v2Mode) {
      setAdapter(loadingUiAdapter)
      oppijaDataNeeded()
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [v2Mode, haettavaTunniste])

  // Versionumeron muuttuessa haetaan vain valittu versio (ei koko näkymää
  // uudelleen), jolloin versiohistoriassa liikkuminen ei lataa sivua uudelleen.
  // Myös opiskeluoikeuden vaihtuminen laukaisee haun: toisen opiskeluoikeuden
  // saman numeroinen versio ei muuta versionumeroa.
  useEffect(() => {
    if (v2Mode) {
      onVersionumeroChange?.()
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [v2Mode, versio?.opiskeluoikeusOid, versio?.versionumero])

  useOnApiSuccess(oppija, (result) => {
    const opiskeluoikeudet = result.data.opiskeluoikeudet
    const oppijaOid = getHenkilöOid(result.data.henkilö) || ''

    setAdapter({
      isLoadingV2: false,
      getOpiskeluoikeusEditor(opiskeluoikeusModel) {
        const tyyppi = modelData(opiskeluoikeusModel, 'tyyppi.koodiarvo')
        const oid = modelData(opiskeluoikeusModel, 'oid')

        const versionumeroParam = opiskeluoikeudenVersionumero(oid)

        const ladattu = opiskeluoikeudet.find(
          (o) =>
            o.tyyppi.koodiarvo === tyyppi && getOpiskeluoikeusOid(o) === oid
        )
        const tallennettu =
          versionumeroParam === null
            ? tallennetutRef.current.get(oid)
            : undefined
        const oo =
          ladattu &&
          tallennettu &&
          (getVersionumero(tallennettu) ?? 0) > (getVersionumero(ladattu) ?? 0)
            ? tallennettu
            : ladattu

        if (!oo || !näytetäänUudellaKäyttöliittymällä(oo)) {
          return undefined
        }
        const Editor: AdaptedOpiskeluoikeusEditor<any> | undefined =
          opiskeluoikeusEditors[oo.tyyppi.koodiarvo]

        // Palautetaan valmis elementti (ei uutta komponenttifunktiota joka
        // renderillä), jolla on versioon sidottu key. Näin React säilyttää
        // editorin re-renderöinneissä eikä kiinnitä sitä uudelleen turhaan
        // (vältetään mm. versiohistorian toistuvat haut), vaan vasta version
        // vaihtuessa — jolloin lomake alustuu uudelleen versioidulla datalla.
        //
        // Key koostuu kahdesta osasta:
        //  - p<param>: osoiterivin versionumero, jos osoite viittaa tähän
        //    opiskeluoikeuteen (muuten 'cur' nykyiselle), jotta
        //    "nykyinen versio" ja "versio N" eivät koskaan törmää vaikka
        //    ladattu versionumero olisi sama. Ilman tätä tallennuksen jälkeen
        //    vanhentunut oppijaFetch (versionumero=1) ja katseltava versio 1
        //    tuottaisivat saman keyn, jolloin lomake ei alustuisi uudelleen.
        //  - d<dataVersio>: tosiasiassa ladatun datan versionumero, jotta
        //    uudelleenkiinnitys tapahtuu vasta kun haettu data on saapunut.
        const ooVer = (oo as { versionumero?: number } | undefined)
          ?.versionumero
        return Editor && oo ? (
          <OpiskeluoikeusEditableContext.Provider
            key={`${oid}:p${versionumeroParam ?? 'cur'}:d${ooVer ?? ''}`}
            value={opiskeluoikeusModel.editable}
          >
            <Editor
              oppijaOid={oppijaOid}
              opiskeluoikeus={oo}
              invalidatable={opiskeluoikeusModel.invalidatable}
            />
          </OpiskeluoikeusEditableContext.Provider>
        ) : undefined
      }
    })
  })

  useOnApiError(oppija, () => {
    setAdapter({
      isLoadingV2: false,
      getOpiskeluoikeusEditor(opiskeluoikeusModel) {
        const tyyppi = modelData(opiskeluoikeusModel, 'tyyppi')?.koodiarvo
        if (Object.keys(opiskeluoikeusEditors).includes(tyyppi)) {
          return (
            <div className="error">
              {t('Näkymää ei saada ladattua. Yritä hetken päästä uudelleen.')}
            </div>
          )
        }
        return undefined
      }
    })
  })

  return v2Mode ? adapter : disabledUiAdapter
}
