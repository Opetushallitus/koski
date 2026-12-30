import { Locator, Page, expect } from '@playwright/test'

export class LukioKatselu {
  private readonly page: Page
  private readonly oid: string | undefined

  koulutusNimi!: Locator
  koulutusKoodi!: Locator
  opiskeluoikeudenTiedot!: Locator
  oppimääräSuoritettu!: Locator
  oppimäärä!: Locator
  toimipiste!: Locator
  suorituskieli!: Locator
  ryhmä!: Locator
  koulusivistyskieli!: Locator
  suoritustyyppiOtsikko!: Locator
  oppiaineetOtsikkoArvioitu!: Locator
  oppiaineetOtsikkoHyväksytystiArvioitu!: Locator
  oppiaineRivit!: Locator
  tallennaBtn!: Locator
  arvosanaVaadittuVirhe!: Locator
  poistaSuoritusLinkki!: Locator
  editBarMessage!: Locator
  erityinenTutkintoLegend!: Locator
  kurssitYhteensä!: Locator

  constructor(page: Page) {
    this.page = page
  }

  private suoritus(testId: string): Locator {
    return this.page.getByTestId(`oo.0.suoritukset.0.${testId}`)
  }

  async goto(oid: string) {
    await this.page.goto(`/koski/oppija/${oid}`)
    await expect(this.page).toHaveURL(/\/koski\/oppija\/1\.2\..*/)

    this.koulutusNimi = this.suoritus('koulutus')
    this.koulutusKoodi = this.suoritus('koulutuskoodi')
    this.opiskeluoikeudenTiedot = this.page.getByTestId(
      'oo.0.opiskeluoikeus.voimassaoloaika'
    )
    this.oppimääräSuoritettu = this.page.getByTestId(
      'oo.0.opiskeluoikeus.oppimääräSuoritettu.value'
    )
    this.oppimäärä = this.suoritus('oppimäärä.value')
    this.toimipiste = this.suoritus('organisaatio.value')
    this.suorituskieli = this.suoritus('suorituskieli.value')
    this.ryhmä = this.suoritus('ryhmä.value')
    this.koulusivistyskieli = this.suoritus('koulusivistyskieli')
    this.suoritustyyppiOtsikko = this.page.getByTestId('oo.0.suoritusTabs.0.tab')
    this.oppiaineetOtsikkoArvioitu = this.page.locator(
      '.LukionOppiaineet__taulukko th'
    ).nth(2)
    this.oppiaineetOtsikkoHyväksytystiArvioitu = this.page
      .locator('.LukionOppiaineet__taulukko th')
      .nth(3)
    this.oppiaineRivit = this.page.locator(
      '.LukionOppiaineet__taulukko tbody tr'
    )
    this.tallennaBtn = this.page.getByTestId('oo.0.opiskeluoikeus.save')
    this.arvosanaVaadittuVirhe = this.page.getByText(
      'Arvosana vaaditaan, koska päätason suoritus on merkitty valmiiksi.'
    )
    this.poistaSuoritusLinkki = this.page.getByRole('button', {
      name: 'Poista suoritus'
    })
    this.editBarMessage = this.page.getByTestId('oo.0.opiskeluoikeus.editStatus')
    this.erityinenTutkintoLegend = this.page.getByText(
      /erityisenä tutkintona suoritettu oppiaine/i
    )
    this.kurssitYhteensä = this.suoritus('laajuus.yhteensa')
  }

  async odotaTilaHistoria(rivit: { päivä: string; tila: string }[]) {
    for (let i = 0; i < rivit.length; i++) {
      const base = `oo.0.opiskeluoikeus.tila.value.items.${i}`
      await expect(this.page.getByTestId(`${base}.date`)).toHaveText(
        rivit[i].päivä
      )
      await expect(this.page.getByTestId(`${base}.tila`)).toContainText(
        rivit[i].tila
      )
    }
  }

  omanÄidinkielenOpinnot() {
    return {
      arvosana: this.suoritus('omanÄidinkielenOpinnot.arvosana'),
      arviointipäivä: this.suoritus('omanÄidinkielenOpinnot.arviointipäivä.value'),
      kieli: this.suoritus('omanÄidinkielenOpinnot.kieli.value'),
      laajuus: this.suoritus('laajuus.value')
    }
  }

  vahvistus() {
    const details = this.suoritus('suorituksenVahvistus.value.details')
    return {
      tila: this.suoritus('suorituksenVahvistus.value.status'),
      päivä: details,
      paikka: details,
      henkilöTeksti: this.suoritus('suorituksenVahvistus.value.henkilö.0')
    }
  }

  oppiaineRivi(koodi: string): Locator {
    return this.page.locator(`[data-koodiarvo="${koodi}"]`)
  }

  kurssi(rivi: Locator, koodi: string): Locator {
    return rivi.locator('li.kurssi').filter({
      has: this.page.locator('.tunniste', { hasText: new RegExp(`^${koodi}$`) })
    })
  }

  kurssinArvosana(kurssi: Locator): Locator {
    return kurssi.locator('.arvosana')
  }

  oppiaineenLaajuusArvioitu(rivi: Locator): Locator {
    return rivi.locator('.LukionOppiaineet__laajuus').nth(0)
  }

  oppiaineenLaajuusHyväksytystiArvioitu(rivi: Locator): Locator {
    return rivi.locator('.LukionOppiaineet__laajuus').nth(1)
  }

  oppiaineenArvosana(rivi: Locator): Locator {
    return rivi.locator('.LukionOppiaineet__arvosana')
  }

  oppiaineenTilaTitle(rivi: Locator): Locator {
    return rivi.locator('.LukionOppiaineet__tila [title]')
  }

  async aloitaMuokkaus() {
    await this.page.getByTestId('oo.0.opiskeluoikeus.edit').click()
  }

  async poistaViimeisinTila() {
    await this.page
      .locator(
        '[data-testid^="oo.0.opiskeluoikeus.tila.edit.items."][data-testid$=".remove"]'
      )
      .click()
  }

  async lisääTila(tila: string) {
    await this.page.getByTestId('oo.0.opiskeluoikeus.tila.edit.add').click()
    await this.page.locator(`label[for*="${tila.toLowerCase()}"]`).click()
    await this.page
      .getByTestId('oo.0.opiskeluoikeus.tila.edit.modal.submit')
      .click()
  }

  async tallenna() {
    await this.page.getByTestId('oo.0.opiskeluoikeus.save').click()
    await expect(this.page.getByTestId('oo.0.opiskeluoikeus.edit')).toBeVisible(
      { timeout: 15000 }
    )
  }

  private async valitseDropdownArvo(toggle: Locator, arvo: string) {
    await toggle.click()
    await toggle
      .locator('..')
      .locator('.Select__optionLabel')
      .filter({ hasText: new RegExp(`^${arvo}$`) })
      .click()
  }

  async muokkaaOppiaineenArvosanaa(rivi: Locator, arvosana: string) {
    await this.valitseDropdownArvo(
      rivi.locator('.LukionOppiaineet__arvosana .Select__toggle'),
      arvosana
    )
  }

  async muokkaaKurssinArvosanaa(kurssi: Locator, arvosana: string) {
    const modaali = await this.avaaKurssinMuokkausModaali(kurssi)
    await this.valitseDropdownArvo(
      modaali.locator('[data-testid$="arvosana.edit"] .Select__toggle'),
      arvosana
    )
    await this.suljeModaali(modaali)
  }

  oppiaineenNimi(rivi: Locator): Locator {
    return rivi.locator('.LukionOppiaineet__nimi')
  }

  async muokkaaKieliaineenKieltä(rivi: Locator, kieli: string) {
    await this.valitseDropdownArvo(
      rivi.locator('.LukionOppiaineet__nimi .Select__toggle'),
      kieli
    )
  }

  async muokkaaOppiaineenSuorituskieltä(rivi: Locator, kieli: string) {
    await this.valitseDropdownArvo(
      rivi.locator('.LukionOppiaineet__suorituskieli .Select__toggle'),
      kieli
    )
  }

  oppiaineenSuorituskieliArvo(rivi: Locator): Locator {
    return rivi.locator('.LukionOppiaineet__suorituskieli .Select__input')
  }

  async avaaKurssinMuokkausModaali(kurssi: Locator): Promise<Locator> {
    const modaali = this.page.locator('[role="dialog"]')
    if ((await modaali.count()) === 0) {
      await kurssi.locator('.tunniste').click()
      await expect(modaali).toBeVisible()
      await this.page.waitForTimeout(300)
    }
    return modaali
  }

  private async suljeModaali(modaali: Locator) {
    await modaali.getByRole('button', { name: 'Sulje' }).click()
  }

  async muokkaaKurssinSuorituskieltä(kurssi: Locator, kieli: string) {
    const modaali = await this.avaaKurssinMuokkausModaali(kurssi)
    await this.valitseDropdownArvo(
      modaali.locator('[data-testid$="suorituskieli.edit.toggle"]'),
      kieli
    )
    await this.suljeModaali(modaali)
  }

  async kurssinPakollinenCheckbox(kurssi: Locator): Promise<Locator> {
    const modaali = await this.avaaKurssinMuokkausModaali(kurssi)
    return modaali
      .locator('[data-testid$="pakollinen.edit"]')
      .getByRole('checkbox')
  }

  async lisääOppiaine(nimi: string) {
    await this.valitseDropdownArvo(
      this.suoritus('uusi-oppiaine.toggle'),
      nimi
    )
  }

  get matematiikanOppimääräToggle(): Locator {
    return this.page.locator(
      '[data-testid$="uusi-oppiaine-matematiikan-oppimäärä.toggle"]'
    )
  }

  async valitseMatematiikanOppimäärä(oppimäärä: string) {
    await this.valitseDropdownArvo(this.matematiikanOppimääräToggle, oppimäärä)
  }

  async poistaOppiaine(rivi: Locator) {
    await rivi
      .locator('> td.LukionOppiaineet__poisto [data-testid$=".poisto"]')
      .click()
  }

  async lisääKurssi(
    rivi: Locator,
    koodi: string,
    laajuus: string,
    pakollinen?: boolean
  ) {
    await rivi.getByText('Lisää osasuoritus').click()

    const dialog = this.page.locator('[role="dialog"]')
    await dialog.locator('.Select__toggle').click()
    await dialog.locator('.Select__input').fill(koodi)
    await dialog
      .locator('.Select__optionLabel')
      .filter({ hasText: new RegExp(`^${koodi}\\b`) })
      .first()
      .click()
    await dialog.locator('.LaajuusField input').fill(laajuus)
    if (pakollinen) {
      await dialog.locator('[data-testid$="pakollinen.input"]').check()
    }
    await dialog.getByRole('button', { name: 'Lisää' }).click()

    return this.kurssi(rivi, koodi)
  }

  async poistaKurssi(kurssi: Locator) {
    await kurssi.locator('[data-testid$=".poisto"]').click()
  }

  async lisääPaikallinenOppiaine(tiedot: {
    koodi: string
    nimi: string
    kuvaus: string
    arvosana: string
  }) {
    await this.valitseDropdownArvo(
      this.suoritus('uusi-oppiaine.toggle'),
      'Lisää...'
    )

    const rivi = this.page
      .locator('.LukionOppiaineet__taulukko tbody tr')
      .last()
    await rivi
      .locator('[data-testid$=".paikallinenKoodi.edit.input"]')
      .fill(tiedot.koodi)
    await rivi
      .locator('[data-testid$=".paikallinenNimi.edit.input"]')
      .fill(tiedot.nimi)
    await rivi
      .locator('[data-testid$=".paikallinenKuvaus.edit.input"]')
      .fill(tiedot.kuvaus)
    await this.muokkaaOppiaineenArvosanaa(rivi, tiedot.arvosana)

    return this.oppiaineRivi(tiedot.koodi)
  }

  async lisääPaikallinenKurssi(
    rivi: Locator,
    tiedot: { tunniste: string; nimi: string; kuvaus: string; laajuus: string }
  ) {
    await rivi.getByText('Lisää osasuoritus').click()

    const dialog = this.page.locator('[role="dialog"]')
    await dialog.locator('.Select__toggle').click()
    await dialog.locator('.Select__input').fill('paikallinen')
    await dialog
      .locator('.Select__optionLabel')
      .filter({ hasText: /^Lisää paikallinen kurssi\.\.\.$/ })
      .click()

    await dialog
      .locator('[data-testid$=".paikallinenKoodi.input"]')
      .fill(tiedot.tunniste)
    await dialog
      .locator('[data-testid$=".paikallinenNimi.input"]')
      .fill(tiedot.nimi)
    await dialog
      .locator('[data-testid$=".paikallinenKuvaus.input"]')
      .fill(tiedot.kuvaus)
    await dialog.locator('.LaajuusField input').fill(tiedot.laajuus)
    await dialog.getByRole('button', { name: 'Lisää' }).click()

    return this.kurssi(rivi, tiedot.tunniste)
  }

  erityinenTutkintoCheckbox(rivi?: Locator) {
    return rivi
      ? rivi
          .locator('[data-testid$=".suoritettuErityisenäTutkintona.edit"]')
          .getByRole('checkbox')
      : this.suoritus('suoritettuErityisenäTutkintona.edit').getByRole(
          'checkbox'
        )
  }

  pakollinenCheckbox(rivi: Locator) {
    return rivi
      .locator('[data-testid$="pakollinen.edit"]')
      .getByRole('checkbox')
      .first()
  }

  laajuusInput(rivi: Locator) {
    return rivi
      .locator('.LukionOppiaineet__laajuus')
      .first()
      .locator('.LaajuusField input')
  }

  oppiaineenFootnoteHint(rivi: Locator) {
    return rivi.locator('.footnote-hint')
  }

  puhviKoe() {
    return {
      arvosana: this.suoritus('puhviKoe.arvosana'),
      kuvaus: this.suoritus('puhviKoe.kuvaus.value'),
      päivä: this.suoritus('puhviKoe.paiva.value')
    }
  }

  suullisenKielitaidonKokeet(): Locator {
    return this.page.getByTestId(
      /^oo\.0\.suoritukset\.0\.suullisenKielitaidonKokeet\.\d+$/
    )
  }

  suullisenKielitaidonKoe(koe: Locator) {
    return {
      kieli: koe.locator('[data-testid$=".kieli"]'),
      arvosana: koe.locator('[data-testid$=".arvosana"]'),
      taitotaso: koe.locator('[data-testid$=".taitotaso"]'),
      kuvaus: koe.locator('[data-testid$=".kuvaus"]'),
      päivä: koe.locator('[data-testid$=".paiva"]')
    }
  }

  lukiodiplomit(): Locator {
    return this.page.getByTestId(/^oo\.0\.suoritukset\.0\.lukiodiplomit2019\.\d+$/)
  }

  lukiodiplomi(diplomi: Locator) {
    return {
      tunniste: diplomi.locator('[data-testid$=".tunniste"]'),
      arvosana: diplomi.locator('[data-testid$=".arvosana"]'),
      kuvaus: diplomi.locator('[data-testid$=".kuvaus"]'),
      päivä: diplomi.locator('[data-testid$=".paiva"]')
    }
  }
}
