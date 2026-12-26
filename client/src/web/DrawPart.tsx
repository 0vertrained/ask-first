import type { ComponentType } from 'react'
import type { Part, PartOf } from '../shared/screen'
import { useOnScreen } from './OnScreen'
import { Button, Choice, Heading, Link, Text } from './parts'

/**
 * Which component draws which part. The type asks for one entry for every kind of part in the schema,
 * so when the schema gets a new kind, this file doesn't compile until somebody has drawn it.
 */
const drawings: { [Name in Part['__typename']]: ComponentType<{ part: PartOf<Name> }> } = {
  Heading,
  Text,
  Choice,
  Button,
  Link,
}

/**
 * The server can be newer than this page and send a kind of part that didn't exist when the page was
 * built. Then there is no entry for it, and the part says itself in plain words.
 */
export function DrawPart({ part }: { part: Part }) {
  const Drawing = drawings[part.__typename] as ComponentType<{ part: Part }> | undefined
  return Drawing ? <Drawing part={part} /> : <p>{(part as Part).inWords}</p>
}

export function Parts({ parts }: { parts: Part[] }) {
  const { pointedAt, onPoint } = useOnScreen()
  return parts.map((part) => (
    <div
      key={part.id}
      className="part"
      data-part={part.__typename}
      data-pointed={part.id === pointedAt}
      onPointerEnter={() => onPoint?.(part.id)}
      onPointerLeave={() => onPoint?.(null)}
    >
      <DrawPart part={part} />
    </div>
  ))
}
