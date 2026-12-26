import { renderToStaticMarkup } from 'react-dom/server'
import { expect, test } from 'vitest'
import type { Part } from '../shared/screen'
import { DrawPart } from './DrawPart'

test('a known part gets its drawing', () => {
  const html = renderToStaticMarkup(
    <DrawPart part={{ __typename: 'Heading', id: 'title', inWords: 'Hello', text: 'Hello', level: 1 }} />,
  )
  expect(html).toBe('<h2 tabindex="-1">Hello</h2>')
})

test('a part from the future says itself in words', () => {
  const future = { __typename: 'Hologram', id: 'x', inWords: 'A small dog waves at you.' } as unknown as Part
  expect(renderToStaticMarkup(<DrawPart part={future} />)).toBe('<p>A small dog waves at you.</p>')
})
