import React, { useState } from 'react'
import { t } from '../../i18n/i18n'
import { CommonPropsWithChildren, common } from '../CommonProps'

export type InfoboxProps = CommonPropsWithChildren

export const Infobox: React.FC<InfoboxProps> = (props) => {
  const [open, setOpen] = useState(false)
  const close = () => setOpen(false)
  return (
    <span {...common(props, ['infobox'])}>
      <span className="info-icon" onClick={() => setOpen(true)} />
      {open && (
        <>
          <div className="info-content-shield" onClick={close} />
          <span className="info-content">
            <button
              className="info-content-close"
              onClick={close}
              aria-label={t('Sulje')}
            />
            {props.children}
          </span>
        </>
      )}
    </span>
  )
}
