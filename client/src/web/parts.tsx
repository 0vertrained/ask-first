import { useId } from 'react'
import type { PartOf } from '../shared/screen'
import { useOnScreen } from './OnScreen'

// One component for each kind of part. None of them knows which screen it is on, or why.

export function Heading({ part }: { part: PartOf<'Heading'> }) {
  // The page around the screen already has an h1, so the screen's title is an h2.
  return part.level === 1 ? <h2 tabIndex={-1}>{part.text}</h2> : <h3>{part.text}</h3>
}

export function Text({ part }: { part: PartOf<'Text'> }) {
  return <p>{part.text}</p>
}

/** Both answers come from the same line of code, so they look the same unless the server says otherwise. */
export function Choice({ part }: { part: PartOf<'Choice'> }) {
  const { picked, missing, pick } = useOnScreen()
  const name = useId()
  const isMissing = missing.includes(part.purpose)
  return (
    <fieldset className="choice" aria-describedby={`${name}-details ${name}-missing`} data-purpose={part.purpose}>
      <legend>{part.question}</legend>
      {part.details.length > 0 && (
        <ul id={`${name}-details`}>
          {part.details.map((line) => (
            <li key={line}>{line}</li>
          ))}
        </ul>
      )}
      <div className="halves">
        {part.options.map((option) => (
          <label key={option.answer} className="half" data-weight={option.weight} data-answer={option.answer}>
            <input
              type="radio"
              name={name}
              checked={picked[part.purpose] === option.answer}
              onChange={() => pick(part.purpose, option.answer)}
            />
            <span>{option.label}</span>
          </label>
        ))}
      </div>
      <p id={`${name}-missing`} className="missing" role="alert">
        {isMissing && part.ifMissing}
      </p>
    </fieldset>
  )
}

export function Button({ part }: { part: PartOf<'Button'> }) {
  const { press } = useOnScreen()
  return (
    <button type="button" className="button" data-weight={part.weight} onClick={() => press(part.action)}>
      {part.label}
    </button>
  )
}

export function Link({ part }: { part: PartOf<'Link'> }) {
  const { open } = useOnScreen()
  return (
    <button type="button" className="link" onClick={() => open(part.opens)}>
      {part.label}
    </button>
  )
}
