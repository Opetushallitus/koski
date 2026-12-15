import React from 'react'
import { TestIdLayer, TestIdText } from '../appstate/useTestId'
import { SuorituksenTilaIcon } from '../components-v2/opiskeluoikeus/OppiaineTable'
import { t } from '../i18n/i18n'
import {
  IBDiplomanAdditionalSubjectSuoritus,
  isIBDiplomanAdditionalSubjectSuoritus
} from '../types/fi/oph/koski/schema/IBDiplomanAdditionalSubjectSuoritus'
import {
  IBDiplomanOppiaineenSuoritus,
  isIBDiplomanOppiaineenSuoritus
} from '../types/fi/oph/koski/schema/IBDiplomanOppiaineenSuoritus'
import { IBDiplomanSuoritus } from '../types/fi/oph/koski/schema/IBDiplomanSuoritus'
import { parasArviointi } from '../util/arvioinnit'
import {
  formatExaminationSession,
  järjestäOppiaineet,
  oppiaineenNimi
} from './ibDiploma'

export type IBDiplomanOppiaineetProps = {
  suoritus: IBDiplomanSuoritus
}

export const IBDiplomanOppiaineet: React.FC<IBDiplomanOppiaineetProps> = ({
  suoritus
}) => {
  const osasuoritukset = suoritus.osasuoritukset || []
  return (
    <>
      <OppiaineTaulukko
        testId="oppiaineet"
        otsikko={t('Oppiaineet')}
        suoritukset={järjestäOppiaineet(
          osasuoritukset.filter(isIBDiplomanOppiaineenSuoritus)
        )}
      />
      <OppiaineTaulukko
        testId="additionalSubjects"
        otsikko={t('Additional subjects')}
        suoritukset={järjestäOppiaineet(
          osasuoritukset.filter(isIBDiplomanAdditionalSubjectSuoritus)
        )}
      />
    </>
  )
}

type OppiaineTaulukkoProps = {
  testId: string
  otsikko: string
  suoritukset: Array<
    IBDiplomanOppiaineenSuoritus | IBDiplomanAdditionalSubjectSuoritus
  >
}

const OppiaineTaulukko: React.FC<OppiaineTaulukkoProps> = ({
  testId,
  otsikko,
  suoritukset
}) =>
  suoritukset.length === 0 ? null : (
    <>
      <h4 className="IBDiplomanOppiaineet__otsikko">{otsikko}</h4>
      <table className="IBDiplomanOppiaineet">
        <thead>
          <tr>
            <th className="IBDiplomanOppiaineet__examinationSession">
              {t('Examination session')}
            </th>
            <th>{t('Oppiaine')}</th>
            <th className="IBDiplomanOppiaineet__taso">{t('Taso')}</th>
            <th className="IBDiplomanOppiaineet__arvosana">{t('Arvosana')}</th>
          </tr>
        </thead>
        <TestIdLayer id={testId}>
          <tbody>
            {suoritukset.map((oppiaine, index) => (
              <TestIdLayer key={index} id={index}>
                <tr>
                  <td>
                    <TestIdText id="examinationSession">
                      {formatExaminationSession(oppiaine.examinationSession)}
                    </TestIdText>
                  </td>
                  <td>
                    <div className="IBDiplomanOppiaineet__oppiaine">
                      <div className="IBDiplomanOppiaineet__icon">
                        <SuorituksenTilaIcon suoritus={oppiaine} />
                      </div>
                      <TestIdText id="nimi">
                        {oppiaineenNimi(oppiaine.koulutusmoduuli)}
                      </TestIdText>
                    </div>
                  </td>
                  <td className="IBDiplomanOppiaineet__taso">
                    <TestIdText id="taso">
                      {oppiaine.koulutusmoduuli.taso?.koodiarvo}
                    </TestIdText>
                  </td>
                  <td className="IBDiplomanOppiaineet__arvosana">
                    <TestIdText id="arvosana">
                      {parasArviointi(oppiaine.arviointi)?.arvosana.koodiarvo}
                    </TestIdText>
                  </td>
                </tr>
              </TestIdLayer>
            ))}
          </tbody>
        </TestIdLayer>
      </table>
    </>
  )
