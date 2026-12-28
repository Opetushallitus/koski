import { parseISODate } from '../date/date'

type SuoritusWithOptionalVahvistus = {
  vahvistus?: {
    päivä: string
  }
}

type OsasuoritusWithKoulutusmoduuli = {
  koulutusmoduuli: object
}

const LAAJUUS_LEIKKURIPÄIVÄ = '2020-08-01'

export const shouldShowLaajuusColumn = ({
  editMode,
  sisältääToimintaAlueita,
  pakollinen,
  suoritus,
  osasuoritukset
}: {
  editMode: boolean
  // Kytketty listan sisältöön, ei taulukon esitystilaan: leikkuri on olemassa
  // epäluotettavien laajuuksien piilottamiseksi, eikä sen pidä avautua siksi,
  // että sekamuotoinen taulukko esitetään oppiainetaulukkona (TOR-2596).
  sisältääToimintaAlueita: boolean
  pakollinen?: boolean
  suoritus?: SuoritusWithOptionalVahvistus
  osasuoritukset: OsasuoritusWithKoulutusmoduuli[]
}): boolean => {
  if (editMode) {
    return true
  }

  if (osasuoritukset.every((s) => !hasLaajuus(s))) {
    return false
  }

  if (!pakollinen && !sisältääToimintaAlueita) {
    return true
  }

  const vahvistettu = suoritus?.vahvistus?.päivä
  return !vahvistettu || vahvistettuLeikkuripäivästäAlkaen(vahvistettu)
}

const hasLaajuus = (suoritus: OsasuoritusWithKoulutusmoduuli): boolean =>
  'laajuus' in suoritus.koulutusmoduuli &&
  !!(suoritus.koulutusmoduuli as { laajuus?: unknown }).laajuus

const vahvistettuLeikkuripäivästäAlkaen = (vahvistusPäivä: string): boolean => {
  const vahvistusDate = parseISODate(vahvistusPäivä)
  const leikkuriDate = parseISODate(LAAJUUS_LEIKKURIPÄIVÄ)

  return !!vahvistusDate && !!leikkuriDate && vahvistusDate >= leikkuriDate
}
