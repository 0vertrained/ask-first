import { useEffect, useId, useState } from 'react'
import { GetRefusedExamplesDocument, type GetRefusedExamplesQuery } from '../generated/graphql'
import { ask } from '../shared/api'
import { pickedBefore } from '../shared/screen'
import { Parts } from '../web/DrawPart'
import { OnScreenContext } from '../web/OnScreen'
import { Frame } from './Frame'

type Example = GetRefusedExamplesQuery['refusedExamples'][number]

/** Screens the server won't send, drawn by the same code as the real ones. Each can be set straight. */
export function Refused() {
  const [examples, setExamples] = useState<Example[]>([])
  useEffect(() => {
    ask(GetRefusedExamplesDocument, {}).then((data) => setExamples(data.refusedExamples))
  }, [])

  return (
    <ul className="refused">
      {examples.map((example) => (
        <Picture key={example.name} example={example} />
      ))}
    </ul>
  )
}

function Picture({ example }: { example: Example }) {
  const [straight, setStraight] = useState(false)
  const title = useId()
  const screen = straight ? example.fixed : example.screen
  return (
    <li>
      <h3 id={title}>{example.name}</h3>
      <Frame leans={!straight}>
        {/* Only a picture. It can't be used, and the words below say what is wrong with it. */}
        <OnScreenContext value={{ picked: pickedBefore(screen), missing: [], pick() {}, press() {}, open() {} }}>
          <div className="halfmoon" inert>
            <div className="screen">
              <Parts parts={screen.parts} />
            </div>
          </div>
        </OnScreenContext>
      </Frame>
      <div className="verdict" aria-live="polite">
        {straight ? (
          <p>
            <b>Fair.</b> The server would send this one.
          </p>
        ) : (
          example.problems.map((problem) => (
            <p key={problem.rule}>
              <b>Refused.</b> {problem.inWords} <span className="soft">{problem.source}</span>
            </p>
          ))
        )}
      </div>
      <button type="button" className="wall-button" aria-describedby={title} onClick={() => setStraight(!straight)}>
        {straight ? 'Hang it crooked again' : 'Set it straight'}
      </button>
    </li>
  )
}
