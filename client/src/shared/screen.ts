import {
  GetScreenDocument,
  SaveAnswersDocument,
  type Answer,
  type AnyPartFragment,
  type GetScreenQuery,
  type Purpose,
  type ScreenName,
} from '../generated/graphql'
import { ask, Refused } from './api'

// What both clients know about a screen. How it looks is up to each of them.

export type Screen = NonNullable<GetScreenQuery['screen']>
export type Part = AnyPartFragment
export type PartOf<Name extends Part['__typename']> = Extract<Part, { __typename: Name }>
export type Picked = Partial<Record<Purpose, Answer>>

export async function getScreen(name: ScreenName): Promise<Screen | null> {
  return (await ask(GetScreenDocument, { name })).screen
}

/** What to say when there is no screen. The server can't be asked for these words, so they are here. */
export function whyNoScreen(error: unknown): string {
  return error instanceof Refused && error.code === 'NOT_SIGNED_IN'
    ? 'Nobody is signed in. Open the demo page and pick somebody first.'
    : "This screen can't be shown right now. Nothing new was switched on."
}

export function questions(parts: Part[]): PartOf<'Choice'>[] {
  return parts.filter((part) => part.__typename === 'Choice')
}

/** Yes on the left and no on the right, on every client and in every question. */
export function answersOf({ yes, no }: PartOf<'Choice'>) {
  return [
    { answer: 'YES' as Answer, ...yes },
    { answer: 'NO' as Answer, ...no },
  ]
}

/** The answers the server marked, because the person gave them before. */
export function pickedBefore(parts: Part[]): Picked {
  const picked: Picked = {}
  for (const question of questions(parts)) {
    const before = answersOf(question).find((option) => option.picked)
    if (before) picked[question.purpose] = before.answer
  }
  return picked
}

export function everything(screen: Screen, answer: Answer): Picked {
  return Object.fromEntries(questions(screen.parts).map((question) => [question.purpose, answer]))
}

export function unanswered(screen: Screen, picked: Picked): Purpose[] {
  return questions(screen.parts)
    .map((question) => question.purpose)
    .filter((purpose) => !picked[purpose])
}

/** The last answers that were sent and never confirmed. */
let unconfirmed: { answers: string; submissionId: string } | undefined

/**
 * Saves the answers. If the server's reply gets lost, nobody knows whether they arrived. Pressing save
 * again with the same answers sends the same id, so they count once. Other answers get an id of their
 * own, so a changed mind counts too.
 *
 * @returns whether the server took every answer. If not, something has changed since this screen was
 * sent, and the person has to see the one of today.
 */
export async function save(screen: Screen, picked: Picked, client: string): Promise<boolean> {
  const answers = questions(screen.parts).map(({ purpose }) => ({ purpose, answer: picked[purpose]! }))
  const same = JSON.stringify([screen.ticket, answers])
  if (unconfirmed?.answers !== same) unconfirmed = { answers: same, submissionId: crypto.randomUUID() }
  try {
    const { saveAnswers } = await ask(SaveAnswersDocument, {
      input: { ticket: screen.ticket!, submissionId: unconfirmed.submissionId, client, answers },
    })
    unconfirmed = undefined
    return saveAnswers.yesNotTaken.length === 0
  } catch (error) {
    if (!(error instanceof Refused)) throw error
    console.error(error)
    unconfirmed = undefined
    return false
  }
}
