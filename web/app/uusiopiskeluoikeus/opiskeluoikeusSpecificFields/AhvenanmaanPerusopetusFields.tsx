import React from 'react'
import { Checkbox } from '../../components-v2/controls/Checkbox'
import { t } from '../../i18n/i18n'
import { DialogPäätasonSuoritusSelect } from '../components/DialogPaatasonSuoritusSelect'
import { SuoritusFieldsProps } from '.'

// Vuosiluokan suoritukset lisätään editorissa, ei tässä dialogissa (kuten
// manner-Suomen perusopetuksessa). Perustetta ei valita lainkaan: Ahvenanmaan
// ops ei ole ePerusteissa, joten diaarinumero kirjataan vakiona.
const piilotettavatPtsTyypit = ['ahvenanmaanperusopetuksenvuosiluokka']

export const AhvenanmaanPerusopetusFields = (props: SuoritusFieldsProps) => (
  <>
    <label>
      {t('Oppimäärä')}
      <DialogPäätasonSuoritusSelect
        state={props.state}
        default="ahvenanmaanperusopetuksenoppimaara"
        hiddenOptions={piilotettavatPtsTyypit}
        testId="oppimäärä"
      />
    </label>
    {props.state.kirjataanToimintaAlueittain.visible && (
      <>
        <Checkbox
          checked={!!props.state.kirjataanToimintaAlueittain.value}
          onChange={props.state.kirjataanToimintaAlueittain.set}
          label="Kirjataan toiminta-alueittain"
          testId="kirjaustapa"
        />
        <p className="uusiVuosiluokka__kirjaustapa-ohje">
          {t('Esitäyttää viisi toiminta-aluetta oppiaineiden sijaan.')}
        </p>
      </>
    )}
  </>
)
