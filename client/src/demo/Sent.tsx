import type { Part, Screen } from '../shared/screen'

type Props = {
  screen: Screen
  pointedAt: string | null
  onPoint: (partId: string | null) => void
}

/** The list of parts, as it came from the server. Pointing at a line marks the part on the screen, and the other way round. */
export function Sent({ screen, pointedAt, onPoint }: Props) {
  return (
    <ol className="sent">
      {screen.parts.map((part) => (
        <li key={part.id}>
          <button
            type="button"
            data-pointed={part.id === pointedAt}
            onPointerEnter={() => onPoint(part.id)}
            onPointerLeave={() => onPoint(null)}
            onFocus={() => onPoint(part.id)}
            onBlur={() => onPoint(null)}
          >
            <b>{part.__typename}</b>
            <span>{inShort(part)}</span>
          </button>
          {part.__typename === 'Choice' && (
            <ul>
              {part.options.map((option) => (
                <li key={option.answer}>
                  <b>{option.answer}</b> {option.picked ? 'marked' : 'not marked'}, {option.weight.toLowerCase()}
                </li>
              ))}
            </ul>
          )}
        </li>
      ))}
    </ol>
  )
}

function inShort(part: Part): string {
  switch (part.__typename) {
    case 'Heading':
    case 'Text':
      return part.text
    case 'Choice':
      return `about ${part.purpose}${part.details.length ? `, with ${part.details.length} lines to read first` : ''}`
    case 'Button':
      return part.action
    case 'Link':
      return `opens ${part.opens}`
    default:
      return "is new here. This page doesn't know it and shows its words instead."
  }
}
