import React from 'react'
import { isAhvenanmaanOppimääränSuoritustyyppi } from '../../ahvenanmaan-perusopetus/oppimaaranSuoritus'
import { suorituksenTyyppi, suoritusTitle } from '../../suoritus/Suoritus'
import Text from '../../i18n/Text'

const isPäättötodistus = (tyyppi) =>
  tyyppi === 'perusopetuksenoppimaara' ||
  isAhvenanmaanOppimääränSuoritustyyppi(tyyppi)

export const suoritusjakoSuoritusTitle = (suoritus) =>
  isPäättötodistus(suorituksenTyyppi(suoritus)) ? (
    <Text name="Päättötodistus" />
  ) : (
    suoritusTitle(suoritus)
  )
