import React, { useLayoutEffect, useRef, useState } from 'react'
import { useOutsideClick } from '../../util/useOutsideClick'
import { common, CommonPropsWithChildren } from '../CommonProps'

export type PositionalPopupAlign = 'left' | 'right'
export type PositionalPopupVertical = 'auto'

export type PositionalPopupProps = CommonPropsWithChildren<{
  open: boolean
  onDismiss?: () => void
  align?: PositionalPopupAlign
  vertical?: PositionalPopupVertical
  parentRef?: React.RefObject<HTMLElement>
}>

export const PositionalPopup: React.FC<PositionalPopupProps> = (props) => {
  const ref = useRef<HTMLDivElement>(null)
  const [openUpward, setOpenUpward] = useState(false)

  useOutsideClick([props.parentRef ?? ref], props.onDismiss, props.open)

  useLayoutEffect(() => {
    if (props.open && props.vertical === 'auto' && ref.current) {
      const rect = ref.current.getBoundingClientRect()
      setOpenUpward(rect.bottom > window.innerHeight)
    } else if (!props.open) {
      setOpenUpward(false)
    }
  }, [props.open, props.vertical])

  return (
    <div
      {...common(props, [
        'PositionalPopup',
        props.align && `PositionalPopup--align-${props.align}`,
        openUpward && 'PositionalPopup--open-upward',
        props.open && `PositionalPopup--open`
      ])}
      role="menu"
      ref={ref}
    >
      <div className="PositionalPopup__overlay">{props.children}</div>
    </div>
  )
}

export type PositionalPopupHolderProps = CommonPropsWithChildren

export const PositionalPopupHolder: React.FC<PositionalPopupHolderProps> = (
  props
) => <div {...common(props, ['PositionalPopupHolder'])}>{props.children}</div>
