import {
  AhvenanmaanAmmatillinenPäätasonSuoritus,
  isAhvenanmaanAmmatillinenPäätasonSuoritus
} from '../types/fi/oph/koski/schema/AhvenanmaanAmmatillinenPaatasonSuoritus'
import {
  AhvenanmaanAmmatillinenOpiskeluoikeus,
  isAhvenanmaanAmmatillinenOpiskeluoikeus
} from '../types/fi/oph/koski/schema/AhvenanmaanAmmatillinenOpiskeluoikeus'
import { AhvenanmaanAmmatillisenTutkinnonOsanSuoritus } from '../types/fi/oph/koski/schema/AhvenanmaanAmmatillisenTutkinnonOsanSuoritus'
import {
  AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus,
  isAhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus
} from '../types/fi/oph/koski/schema/AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus'
import { isAhvenanmaanAmmatillisenTutkinnonOsittainenSuoritus } from '../types/fi/oph/koski/schema/AhvenanmaanAmmatillisenTutkinnonOsittainenSuoritus'
import { isAhvenanmaanAmmatillisenTutkinnonSuoritus } from '../types/fi/oph/koski/schema/AhvenanmaanAmmatillisenTutkinnonSuoritus'
import {
  AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus,
  isAhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus
} from '../types/fi/oph/koski/schema/AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus'
import { AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanSuoritus } from '../types/fi/oph/koski/schema/AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanSuoritus'
import { AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus } from '../types/fi/oph/koski/schema/AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus'
import { AmmatillinenOpiskeluoikeus } from '../types/fi/oph/koski/schema/AmmatillinenOpiskeluoikeus'
import {
  AmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus,
  isAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus
} from '../types/fi/oph/koski/schema/AmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus'
import {
  AmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus,
  isAmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus
} from '../types/fi/oph/koski/schema/AmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus'
import { AmmatillisenTutkinnonOsanSuoritus } from '../types/fi/oph/koski/schema/AmmatillisenTutkinnonOsanSuoritus'
import { Koodistokoodiviite } from '../types/fi/oph/koski/schema/Koodistokoodiviite'
import {
  AmmatillisenTutkinnonOsittainenSuoritus,
  isAmmatillisenTutkinnonOsittainenSuoritus
} from '../types/fi/oph/koski/schema/AmmatillisenTutkinnonOsittainenSuoritus'
import {
  AmmatillisenTutkinnonSuoritus,
  isAmmatillisenTutkinnonSuoritus
} from '../types/fi/oph/koski/schema/AmmatillisenTutkinnonSuoritus'
import {
  isMuunAmmatillisenTutkinnonOsanSuoritus,
  MuunAmmatillisenTutkinnonOsanSuoritus
} from '../types/fi/oph/koski/schema/MuunAmmatillisenTutkinnonOsanSuoritus'
import {
  isMuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus,
  MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus
} from '../types/fi/oph/koski/schema/MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus'
import {
  isOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus,
  OsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus
} from '../types/fi/oph/koski/schema/OsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus'
import {
  isOsittaisenAmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus,
  OsittaisenAmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus
} from '../types/fi/oph/koski/schema/OsittaisenAmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus'
import { OsittaisenAmmatillisenTutkinnonOsanSuoritus } from '../types/fi/oph/koski/schema/OsittaisenAmmatillisenTutkinnonOsanSuoritus'
import {
  isYhteisenAmmatillisenTutkinnonOsanSuoritus,
  YhteisenAmmatillisenTutkinnonOsanSuoritus
} from '../types/fi/oph/koski/schema/YhteisenAmmatillisenTutkinnonOsanSuoritus'
import {
  isYhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus,
  YhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus
} from '../types/fi/oph/koski/schema/YhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus'
import { YhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus } from '../types/fi/oph/koski/schema/YhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus'

// Ammatillisen tutkinnon (koko tutkinto) ja ammatillisen tutkinnon osan/osien
// suorituksilla on skeemassa omat, kentiltään samanlaiset tutkinnon osien
// suoritusluokat. Käyttöliittymä käsittelee molempia samoilla komponenteilla;
// luokka valitaan vain uutta osasuoritusta luotaessa päätason suorituksen
// mukaan. Osia useasta tutkinnosta -suoritus ei kuulu tähän, koska sen osat
// liittyvät aina johonkin toiseen tutkintoon eivätkä yhteen perusteeseen.
//
// Ahvenanmaan ammatillisen koulutuksen päätason suorituksilla on samat
// tutkinnon osien suoritusluokat kuin manner-Suomen vastineillaan, joten
// tutkinnon osien komponentit käsittelevät myös niitä. Poikkeus ovat
// jatko-opintovalmiuksia tukevien opintojen suoritukset, joilla on omat
// Ahvenanmaan luokat, koska niiden lukio-opinnoilla ei ole perustetta.

export type AmisTutkinnonSuoritus =
  | AmmatillisenTutkinnonSuoritus
  | AmmatillisenTutkinnonOsittainenSuoritus
  | AhvenanmaanAmmatillinenPäätasonSuoritus

export const isAmisTutkinnonSuoritus = (
  s: unknown
): s is AmisTutkinnonSuoritus =>
  isAmmatillisenTutkinnonSuoritus(s) ||
  isAmmatillisenTutkinnonOsittainenSuoritus(s) ||
  isAhvenanmaanAmmatillinenPäätasonSuoritus(s)

export type AmisTaiAhvenanmaanOpiskeluoikeus =
  AmmatillinenOpiskeluoikeus | AhvenanmaanAmmatillinenOpiskeluoikeus

export const tutkintoKentänNimi = (
  opiskeluoikeus: AmisTaiAhvenanmaanOpiskeluoikeus
): string =>
  isAhvenanmaanAmmatillinenOpiskeluoikeus(opiskeluoikeus)
    ? 'Tutkinnon peruste'
    : 'Tutkinto'

export const isKokoTutkinnonSuoritus = (s: unknown): boolean =>
  isAmmatillisenTutkinnonSuoritus(s) ||
  isAhvenanmaanAmmatillisenTutkinnonSuoritus(s)

export type AmisTutkinnonOsanSuoritus =
  | AmmatillisenTutkinnonOsanSuoritus
  | OsittaisenAmmatillisenTutkinnonOsanSuoritus
  | AhvenanmaanAmmatillisenTutkinnonOsanSuoritus
  | AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanSuoritus

export type AmisYhteisenTutkinnonOsanSuoritus =
  | YhteisenAmmatillisenTutkinnonOsanSuoritus
  | YhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus

export const isAmisYhteisenTutkinnonOsanSuoritus = (
  s: unknown
): s is AmisYhteisenTutkinnonOsanSuoritus =>
  isYhteisenAmmatillisenTutkinnonOsanSuoritus(s) ||
  isYhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus(s)

export type AmisMuunTutkinnonOsanSuoritus =
  | MuunAmmatillisenTutkinnonOsanSuoritus
  | MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus

export const isAmisMuunTutkinnonOsanSuoritus = (
  s: unknown
): s is AmisMuunTutkinnonOsanSuoritus =>
  isMuunAmmatillisenTutkinnonOsanSuoritus(s) ||
  isMuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus(s)

export type AmisKorkeakouluopintoSuoritus =
  | AmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus
  | OsittaisenAmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus

export const isAmisKorkeakouluopintoSuoritus = (
  s: unknown
): s is AmisKorkeakouluopintoSuoritus =>
  isAmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus(s) ||
  isOsittaisenAmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus(s)

export type AmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus =
  | AmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus
  | OsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus
  | AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus
  | AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus

export const isAmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus = (
  s: unknown
): s is AmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus =>
  isAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
    s
  ) ||
  isOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
    s
  ) ||
  isAhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
    s
  ) ||
  isAhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
    s
  )

export type AmisJatkoOpintovalmiuksiaTukevienOpintojenOsasuoritus =
  | YhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus
  | AhvenanmaanYhteistenTutkinnonOsienOsaAlueidenTaiLukioOpintojenTaiMuidenOpintovalmiuksiaTukevienOpintojenOsasuoritus

export const isOsittaisenTutkinnonJatkoOpintovalmiuksiaTukevienOpintojenSuoritus =
  (s: unknown): boolean =>
    isOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
      s
    ) ||
    isAhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
      s
    )

type YhteisenOsanKentät = Parameters<
  typeof YhteisenAmmatillisenTutkinnonOsanSuoritus
>[0]

export const newYhteisenTutkinnonOsanSuoritus = (
  päätasonSuoritus: AmisTutkinnonSuoritus,
  kentät: YhteisenOsanKentät
): AmisYhteisenTutkinnonOsanSuoritus =>
  isKokoTutkinnonSuoritus(päätasonSuoritus)
    ? YhteisenAmmatillisenTutkinnonOsanSuoritus(kentät)
    : YhteisenOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus(kentät)

type MuunOsanKentät = Parameters<
  typeof MuunAmmatillisenTutkinnonOsanSuoritus
>[0]

export const newMuunTutkinnonOsanSuoritus = (
  päätasonSuoritus: AmisTutkinnonSuoritus,
  kentät: MuunOsanKentät
): AmisMuunTutkinnonOsanSuoritus =>
  isKokoTutkinnonSuoritus(päätasonSuoritus)
    ? MuunAmmatillisenTutkinnonOsanSuoritus(kentät)
    : MuunOsittaisenAmmatillisenTutkinnonTutkinnonosanSuoritus(kentät)

type ValinnanMahdollisuudenKentät = {
  tutkinnonOsanRyhmä?: Koodistokoodiviite<'ammatillisentutkinnonosanryhma', '1'>
}

export const newKorkeakouluopintoSuoritus = (
  päätasonSuoritus: AmisTutkinnonSuoritus,
  kentät: ValinnanMahdollisuudenKentät
): AmisKorkeakouluopintoSuoritus =>
  isKokoTutkinnonSuoritus(päätasonSuoritus)
    ? AmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus(kentät)
    : OsittaisenAmmatillisenTutkinnonOsanKorkeakouluopintoSuoritus(kentät)

export const newJatkoOpintovalmiuksiaTukevienOpintojenSuoritus = (
  päätasonSuoritus: AmisTutkinnonSuoritus,
  kentät: ValinnanMahdollisuudenKentät
): AmisJatkoOpintovalmiuksiaTukevienOpintojenSuoritus => {
  if (isAhvenanmaanAmmatillisenTutkinnonSuoritus(päätasonSuoritus)) {
    return AhvenanmaanAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
      kentät
    )
  }
  if (isAhvenanmaanAmmatillisenTutkinnonOsittainenSuoritus(päätasonSuoritus)) {
    return AhvenanmaanOsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
      kentät
    )
  }
  return isKokoTutkinnonSuoritus(päätasonSuoritus)
    ? AmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
        kentät
      )
    : OsittaisenAmmatillisenTutkinnonOsanJatkoOpintovalmiuksiaTukevienOpintojenSuoritus(
        kentät
      )
}
