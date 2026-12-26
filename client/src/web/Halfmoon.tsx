import {
  addTransitionType,
  startTransition,
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  ViewTransition,
} from 'react'
import type { Action, Answer, Purpose, ScreenName } from '../generated/graphql'
import { Refused } from '../shared/api'
import {
  everything,
  getScreen,
  pickedBefore,
  save,
  unanswered,
  whyNoScreen,
  type Picked,
  type Shown,
} from '../shared/screen'
import './halfmoon.css'
import { Home } from './Home'
import { OnScreenContext } from './OnScreen'
import { Parts } from './DrawPart'

const CLIENT = 'web 1.0'

type Props = {
  /** Told whenever another screen is shown. */
  onShow?: (name: ScreenName) => void
  /** The part that somebody points at on the demo page. */
  pointedAt?: string | null
  onPoint?: (partId: string | null) => void
}

/**
 * Halfmoon as the person sees it, a streaming service that doesn't exist. It opens with whatever the
 * server wants to ask, and with the home page if that is nothing. It knows no rules, no regions and no
 * test groups.
 */
export function Halfmoon({ onShow, pointedAt, onPoint }: Props) {
  const [shown, setShown] = useState<Shown | null>(null)
  const [picked, setPicked] = useState<Picked>({})
  const [showMissing, setShowMissing] = useState(false)
  const [trouble, setTrouble] = useState('')
  const page = useRef<HTMLDivElement>(null)
  const cameFrom = useRef<ScreenName>('OPENING')
  const movedByThePerson = useRef(false)

  const show = useCallback(
    async (name: ScreenName, keep: Picked = {}) => {
      setTrouble('')
      setShowMissing(false)
      try {
        // Nothing to ask means the home page, and the server fills the lines at its bottom.
        const next = (await getScreen(name)) ?? (await getScreen('FOOTER'))
        startTransition(() => {
          addTransitionType(next?.screen.name === 'FOOTER' ? 'home' : 'screen')
          setShown(next)
          setPicked(next ? { ...pickedBefore(next.screen), ...keep } : {})
        })
        if (next) onShow?.(next.screen.name)
      } catch (error) {
        console.error(error)
        setShown(null)
        setTrouble(whyNoScreen(error))
      }
    },
    [onShow],
  )

  useEffect(() => {
    show('OPENING')
  }, [show])

  // After a press the focus goes to the new title, so that a screen reader goes on there.
  useEffect(() => {
    if (!movedByThePerson.current) return
    movedByThePerson.current = false
    page.current?.querySelector<HTMLElement>('.screen h2')?.focus()
  }, [shown])

  async function go(name: ScreenName, keep?: Picked) {
    movedByThePerson.current = true
    await show(name, keep)
  }

  async function saveAndGoOn(shown: Shown, answers: Picked) {
    if (unanswered(shown.screen, answers).length > 0) {
      setShowMissing(true)
      return
    }
    try {
      await save(shown, answers, CLIENT)
    } catch (error) {
      setTrouble(error instanceof Refused ? error.message : shown.screen.ifSavingFails)
      return
    }
    await go('OPENING')
  }

  function press(action: Action) {
    if (!shown) return
    const does: Record<Action, () => void> = {
      SAVE: () => saveAndGoOn(shown, picked),
      YES_TO_ALL: () => saveAndGoOn(shown, everything(shown.screen, 'YES')),
      NO_TO_ALL: () => saveAndGoOn(shown, everything(shown.screen, 'NO')),
      BACK: () => (shown.screen.name === 'DETAILS' ? go(cameFrom.current, picked) : go('OPENING')),
    }
    does[action]?.()
  }

  function open(name: ScreenName) {
    if (shown) cameFrom.current = shown.screen.name
    go(name, picked)
  }

  const onScreen = useMemo(
    () => ({
      picked,
      missing: shown && showMissing ? unanswered(shown.screen, picked) : [],
      pick: (purpose: Purpose, answer: Answer) => setPicked((earlier) => ({ ...earlier, [purpose]: answer })),
      press,
      open,
      pointedAt,
      onPoint,
    }),
    [picked, shown, showMissing, pointedAt, onPoint],
  )

  return (
    <OnScreenContext value={onScreen}>
      <div className="halfmoon" ref={page} lang={shown?.screen.language}>
        {shown && (
          <ViewTransition key={shown.screen.name} default="none" enter={{ home: 'moonrise', default: 'auto' }} exit="auto">
            <div className="screen" data-screen={shown.screen.name}>
              {shown.screen.name === 'FOOTER' ? <Home footer={shown.screen.parts} /> : <Parts parts={shown.screen.parts} />}
            </div>
          </ViewTransition>
        )}
        <p className="trouble" role="alert">
          {trouble}
        </p>
      </div>
    </OnScreenContext>
  )
}
