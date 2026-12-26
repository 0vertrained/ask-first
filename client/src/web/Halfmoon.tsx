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
import {
  everything,
  getScreen,
  pickedBefore,
  save,
  unanswered,
  whyNoScreen,
  type Picked,
  type Screen,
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
  const [screen, setScreen] = useState<Screen | null>(null)
  const [picked, setPicked] = useState<Picked>({})
  const [showMissing, setShowMissing] = useState(false)
  const [trouble, setTrouble] = useState('')
  const page = useRef<HTMLDivElement>(null)
  const cameFrom = useRef<ScreenName>('OPENING')
  const movedByThePerson = useRef(false)

  const show = useCallback(
    async (name: ScreenName, keep: Picked = {}, notTaken = false) => {
      setTrouble('')
      setShowMissing(false)
      try {
        // Nothing to ask means the home page, and the server fills the lines at its bottom.
        const next = (await getScreen(name)) ?? (await getScreen('FOOTER'))
        const change = () => {
          setScreen(next)
          setPicked(next ? { ...pickedBefore(next.parts), ...keep } : {})
        }
        // A browser refuses to animate a page that nobody sees, for example in a tab in the background.
        if (document.hidden) change()
        else {
          startTransition(() => {
            addTransitionType(next?.name === 'FOOTER' ? 'home' : 'screen')
            change()
          })
        }
        if (next && notTaken) setTrouble(next.ifNotTaken)
        if (next) onShow?.(next.name)
      } catch (error) {
        console.error(error)
        setScreen(null)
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
  }, [screen])

  async function go(name: ScreenName, keep?: Picked, notTaken?: boolean) {
    movedByThePerson.current = true
    await show(name, keep, notTaken)
  }

  async function saveAndGoOn(screen: Screen, answers: Picked) {
    if (unanswered(screen, answers).length > 0) {
      setShowMissing(true)
      return
    }
    try {
      if (await save(screen, answers, CLIENT)) await go('OPENING')
      else await go(screen.name, {}, true)
    } catch (error) {
      console.error(error)
      setTrouble(screen.ifSavingFails)
    }
  }

  function press(action: Action) {
    if (!screen) return
    const does: Record<Action, () => void> = {
      SAVE: () => saveAndGoOn(screen, picked),
      YES_TO_ALL: () => saveAndGoOn(screen, everything(screen, 'YES')),
      NO_TO_ALL: () => saveAndGoOn(screen, everything(screen, 'NO')),
      BACK: () => (screen.name === 'DETAILS' ? go(cameFrom.current, picked) : go('OPENING')),
    }
    does[action]?.()
  }

  function open(name: ScreenName) {
    if (screen) cameFrom.current = screen.name
    go(name, picked)
  }

  const onScreen = useMemo(
    () => ({
      picked,
      missing: screen && showMissing ? unanswered(screen, picked) : [],
      pick: (purpose: Purpose, answer: Answer) => setPicked((earlier) => ({ ...earlier, [purpose]: answer })),
      press,
      open,
      pointedAt,
      onPoint,
    }),
    [picked, screen, showMissing, pointedAt, onPoint],
  )

  return (
    <OnScreenContext value={onScreen}>
      <div className="halfmoon" ref={page} lang={screen?.language}>
        {screen && (
          <ViewTransition key={screen.name} default="none" enter={{ home: 'moonrise', default: 'auto' }} exit="auto">
            <div className="screen" data-screen={screen.name}>
              {screen.name === 'FOOTER' ? <Home footer={screen.parts} /> : <Parts parts={screen.parts} />}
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
