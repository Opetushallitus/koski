import { Page } from '@playwright/test'
import { expect, test } from './base'
import { kansalainen, virkailija } from './setup/auth'

// IB-Diploma Dani (040701A002J): IB-koulutuksen opiskeluoikeus ja IB Diploma (IBO).
const dani = '1.2.246.562.24.00000000234'

const oppiaineidenSarake = (
  page: Page,
  prefix: string,
  sarake: string,
  taulukko = 'oppiaineet'
) =>
  page.getByTestId(new RegExp(`^${prefix}\\.${taulukko}\\.\\d+\\.${sarake}$`))

const oppiaineet = [
  'Language A: literature, suomi',
  'B-language, englanti',
  'History',
  'Biology',
  'Mathematics: analysis and approaches',
  'Physics'
]

const additionalSubjects = ['Chemistry']

test.describe('IB Diploma (IBO)', () => {
  test.describe('OPH-pääkäyttäjä', () => {
    test.use({ storageState: virkailija('pää') })

    test.beforeAll(async ({ fixtures }) => {
      await fixtures.reset()
    })

    test('näyttää diploman tiedot ilman muokkausta', async ({
      page,
      oppijaPage
    }) => {
      await oppijaPage.goto(dani)
      await oppijaPage.selectOpiskeluoikeus('ibdiplomaibo')

      await expect(
        page.getByTestId('opiskeluoikeustyyppi-ibdiplomaibo')
      ).not.toContainText(/2016|valmistunut/i)
      await expect(page.getByTestId('oo.0.opiskeluoikeus.nimi')).toHaveText(
        'International Baccalaureate Organization, IB Diploma (IBO)'
      )
      await expect(
        page.getByTestId('oo.0.opiskeluoikeus.iboTunniste')
      ).toHaveText('dip123')

      const suoritus = 'oo.0.suoritukset.0'
      await expect(page.getByTestId(`${suoritus}.koulutus`)).toHaveText(
        'IB-tutkinto (International Baccalaureate)'
      )
      await expect(page.getByTestId(`${suoritus}.toimipiste`)).toHaveText(
        'International Baccalaureate Organization'
      )
      await expect(
        page.getByTestId(`${suoritus}.examinationSession`)
      ).toHaveText('Toukokuu 2016')
      await expect(
        page.getByTestId(`${suoritus}.extendedEssay.oppiaine`)
      ).toHaveText('Language A: language and literature, portugali')
      await expect(
        page.getByTestId(`${suoritus}.extendedEssay.arvosana`)
      ).toHaveText('B')
      await expect(
        page.getByTestId(`${suoritus}.theoryOfKnowledge.arvosana`)
      ).toHaveText('A')
      await expect(page.getByTestId(`${suoritus}.corePoints`)).toHaveText('2')
      await expect(page.getByTestId(`${suoritus}.totalPoints`)).toHaveText('37')
      await expect(page.getByTestId(`${suoritus}.result`)).toHaveText(
        'Diploma awarded'
      )
      await expect(
        page.getByTestId(`${suoritus}.suorituksenVahvistus.value.status`)
      ).toHaveText('Suoritus valmis')
      await expect(
        page.getByTestId(`${suoritus}.suorituksenVahvistus.value.details`)
      ).toHaveText(
        'Vahvistus: 6.7.2016 International Baccalaureate Organization'
      )

      await expect(oppiaineidenSarake(page, suoritus, 'nimi')).toHaveText(
        oppiaineet
      )
      await expect(oppiaineidenSarake(page, suoritus, 'taso')).toHaveText([
        'HL',
        'HL',
        'HL',
        'SL',
        'SL',
        'SL'
      ])
      await expect(oppiaineidenSarake(page, suoritus, 'arvosana')).toHaveText([
        '7',
        '6',
        '6',
        '6',
        '5',
        '5'
      ])
      await expect(
        oppiaineidenSarake(page, suoritus, 'examinationSession')
      ).toHaveText([
        'Toukokuu 2016',
        'Toukokuu 2016',
        'Toukokuu 2016',
        'Toukokuu 2016',
        'Toukokuu 2016',
        'Toukokuu 2016'
      ])

      await expect(
        oppiaineidenSarake(page, suoritus, 'nimi', 'additionalSubjects')
      ).toHaveText(additionalSubjects)
      await expect(
        oppiaineidenSarake(page, suoritus, 'taso', 'additionalSubjects')
      ).toHaveText(['SL'])
      await expect(
        oppiaineidenSarake(page, suoritus, 'arvosana', 'additionalSubjects')
      ).toHaveText(['5'])
      await expect(
        oppiaineidenSarake(
          page,
          suoritus,
          'examinationSession',
          'additionalSubjects'
        )
      ).toHaveText(['Marraskuu 2015'])

      await expect(
        page.getByTestId('oo.0.opiskeluoikeus.voimassaoloaika')
      ).toHaveCount(0)
      await expect(
        page.getByTestId(/^oo\.0\.opiskeluoikeus\.tila/)
      ).toHaveCount(0)
      await expect(page.getByTestId('oo.0.opiskeluoikeus.edit')).toHaveCount(0)
      await expect(
        page.getByTestId('oo.0.opiskeluoikeus.invalidate.button')
      ).toBeVisible()
    })
  })

  test.describe('Kansalainen', () => {
    test.use({ storageState: kansalainen('040701A002J') })

    test.beforeEach(async ({ fixtures }) => {
      await fixtures.apiLoginAsUser('kalle', 'kalle')
      await fixtures.reset()
      await fixtures.apiLogout()
    })

    test('näkee diploman omissa tiedoissa ilman muokkausta', async ({
      page,
      kansalainenPage
    }) => {
      await kansalainenPage.goto()
      await expect(
        page
          .getByTestId(/^oo\.\d+\.opiskeluoikeus\.nimi$/)
          .filter({ hasText: 'IB Diploma (IBO)' })
      ).toHaveText('IB Diploma (IBO)')
      await page
        .getByTestId(/^oo\.\d+\.opiskeluoikeus\.expand$/)
        .filter({ hasText: 'IB Diploma (IBO)' })
        .click()

      const suoritus = 'oo\\.\\d+\\.suoritukset\\.0'
      await expect(
        page.getByTestId(new RegExp(`^${suoritus}\\.examinationSession$`))
      ).toHaveText('Toukokuu 2016')
      await expect(
        page.getByTestId(new RegExp(`^${suoritus}\\.result$`))
      ).toHaveText('Diploma awarded')
      await expect(oppiaineidenSarake(page, suoritus, 'nimi')).toHaveText(
        oppiaineet
      )
      await expect(
        oppiaineidenSarake(page, suoritus, 'nimi', 'additionalSubjects')
      ).toHaveText(additionalSubjects)

      // Koulutuksen koodiarvoa ei näytetä kansalaiselle.
      await expect(page.getByText('301102')).toHaveCount(0)
      await expect(
        page.getByTestId(/opiskeluoikeus\.voimassaoloaika$/)
      ).toHaveCount(0)
      await expect(page.getByTestId(/opiskeluoikeus\.edit$/)).toHaveCount(0)
    })
  })
})
