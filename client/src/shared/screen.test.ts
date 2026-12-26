import { afterEach, expect, test, vi } from 'vitest'
import { everything, pickedBefore, save, unanswered, type Part, type Screen } from './screen'

const question = (purpose: 'ADS' | 'MEASUREMENT', picked?: 'YES' | 'NO'): Part => ({
  __typename: 'Choice',
  id: purpose,
  inWords: purpose,
  purpose,
  question: purpose,
  details: [],
  ifMissing: 'Pick one',
  yes: { label: 'Yes', weight: 'PLAIN', picked: picked === 'YES' },
  no: { label: 'No', weight: 'PLAIN', picked: picked === 'NO' },
})

const screen: Screen = {
  ticket: 'ticket-1',
  name: 'CHOICES',
  language: 'en',
  ifSavingFails: 'Again',
  ifNotTaken: 'Look again',
  parts: [question('ADS'), question('MEASUREMENT')],
}

afterEach(() => vi.unstubAllGlobals())

test('only answers the server marked count as picked before', () => {
  expect(pickedBefore([question('ADS', 'NO'), question('MEASUREMENT')])).toEqual({ ADS: 'NO' })
})

test('a question without an answer is missing, and no answer is ever filled in', () => {
  expect(unanswered(screen, {})).toEqual(['ADS', 'MEASUREMENT'])
  expect(unanswered(screen, { ADS: 'YES' })).toEqual(['MEASUREMENT'])
  expect(unanswered(screen, everything(screen, 'NO'))).toEqual([])
})

/** Answers each request with the next reply and keeps the ids that were sent. */
function serverThatReplies(...replies: (Response | 'nothing')[]) {
  const ids: string[] = []
  vi.stubGlobal('fetch', async (_: string, { body }: { body: string }) => {
    ids.push(JSON.parse(body).variables.input.submissionId)
    const reply = replies.shift()!
    if (reply === 'nothing') throw new TypeError('Failed to fetch')
    return reply
  })
  return ids
}

const stored = (...yesNotTaken: string[]) => Response.json({ data: { saveAnswers: { yesNotTaken } } })

test('the same answers are sent again with the same id, and other answers with another', async () => {
  const ids = serverThatReplies('nothing', 'nothing', stored(), stored())
  await expect(save(screen, everything(screen, 'YES'), 'test')).rejects.toThrow()
  await expect(save(screen, everything(screen, 'YES'), 'test')).rejects.toThrow()
  await save(screen, everything(screen, 'NO'), 'test')
  await save(screen, everything(screen, 'NO'), 'test')

  expect(ids[1], 'nobody knows whether the first one arrived').toBe(ids[0])
  expect(ids[2], 'a changed mind is a new submission').not.toBe(ids[0])
  expect(ids[3], 'the last one was confirmed, so this is a new one').not.toBe(ids[2])
})

test('an accident on the server is not taken for success', async () => {
  serverThatReplies(
    Response.json({ status: 500, error: 'Internal Server Error' }, { status: 500 }),
    Response.json({ data: null, errors: [{ message: 'Oops', extensions: { code: 'INTERNAL' } }] }),
  )
  await expect(save(screen, everything(screen, 'NO'), 'test')).rejects.toThrow('500')
  await expect(save(screen, everything(screen, 'NO'), 'test')).rejects.toThrow('Oops')
})

test('when an answer was not taken, the screen is out of date', async () => {
  vi.spyOn(console, 'error').mockImplementation(() => {})
  serverThatReplies(
    stored(),
    stored('ADS'),
    Response.json({ data: null, errors: [{ message: 'Not your ticket', extensions: { code: 'NOT_ALLOWED' } }] }),
  )
  expect(await save(screen, everything(screen, 'YES'), 'test')).toBe(true)
  expect(await save(screen, everything(screen, 'YES'), 'test')).toBe(false)
  expect(await save(screen, everything(screen, 'YES'), 'test')).toBe(false)
})
