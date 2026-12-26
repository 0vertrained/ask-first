import { createContext, useContext } from 'react'
import type { Action, Answer, Purpose, ScreenName } from '../generated/graphql'
import type { Picked } from '../shared/screen'

/** What a part can do besides showing itself. */
export type OnScreen = {
  picked: Picked
  missing: Purpose[]
  pick: (purpose: Purpose, answer: Answer) => void
  press: (action: Action) => void
  open: (name: ScreenName) => void
  /** Only for the demo page, which shows the server's list next to the screen. */
  pointedAt?: string | null
  onPoint?: (partId: string | null) => void
}

export const OnScreenContext = createContext<OnScreen>({
  picked: {},
  missing: [],
  pick() {},
  press() {},
  open() {},
})

export const useOnScreen = () => useContext(OnScreenContext)
