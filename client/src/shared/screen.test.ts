import { expect, test } from 'vitest'
import { everything, pickedBefore, unanswered, type Part, type Screen } from './screen'

const question = (purpose: 'ADS' | 'MEASUREMENT', picked?: 'YES' | 'NO'): Part => ({
  __typename: 'Choice',
  id: purpose,
  inWords: purpose,
  purpose,
  question: purpose,
  details: [],
  ifMissing: 'Pick one',
  options: (['YES', 'NO'] as const).map((answer) => ({
    answer,
    label: answer,
    weight: 'PLAIN' as const,
    picked: answer === picked,
  })),
})

const screen = (...parts: Part[]): Screen => ({
  name: 'CHOICES',
  textVersion: 1,
  language: 'en',
  ifSavingFails: 'Again',
  parts,
})

test('only answers the server marked count as picked before', () => {
  expect(pickedBefore(screen(question('ADS', 'NO'), question('MEASUREMENT')))).toEqual({ ADS: 'NO' })
})

test('a question without an answer is missing, and no answer is ever filled in', () => {
  const both = screen(question('ADS'), question('MEASUREMENT'))
  expect(unanswered(both, {})).toEqual(['ADS', 'MEASUREMENT'])
  expect(unanswered(both, { ADS: 'YES' })).toEqual(['MEASUREMENT'])
  expect(unanswered(both, everything(both, 'NO'))).toEqual([])
})
