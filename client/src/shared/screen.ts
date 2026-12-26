import {
  GetScreenDocument,
  SaveAnswersDocument,
  type Answer,
  type PartsFragment,
  type Purpose,
  type ScreenName,
} from '../generated/graphql'
import { ask, Refused } from './api'

// What both clients know about a screen. How it looks is up to each of them.

export type Screen = PartsFragment
export type Part = Screen['parts'][number]
export type PartOf<Name extends Part['__typename']> = Extract<Part, { __typename: Name }>
export type Picked = Partial<Record<Purpose, Answer>>

/** One screen on display. Its submission id stays the same when somebody presses save twice. */
export type Shown = { screen: Screen; submissionId: string }

export async function getScreen(name: ScreenName): Promise<Shown | null> {
  const { screen } = await ask(GetScreenDocument, { name })
  return screen && { screen, submissionId: crypto.randomUUID() }
}

/** What to say when there is no screen. The server can't be asked for these words, so they are here. */
export function whyNoScreen(error: unknown): string {
  return error instanceof Refused && error.code === 'NOT_SIGNED_IN'
    ? 'Nobody is signed in. Open the demo page and pick somebody first.'
    : "This screen can't be shown right now. Nothing new was switched on."
}

export function questions(screen: Screen): PartOf<'Choice'>[] {
  return screen.parts.filter((part) => part.__typename === 'Choice')
}

/** The answers the server marked, because the person gave them before. */
export function pickedBefore(screen: Screen): Picked {
  const picked: Picked = {}
  for (const question of questions(screen)) {
    const before = question.options.find((option) => option.picked)
    if (before) picked[question.purpose] = before.answer
  }
  return picked
}

export function everything(screen: Screen, answer: Answer): Picked {
  return Object.fromEntries(questions(screen).map((question) => [question.purpose, answer]))
}

export function unanswered(screen: Screen, picked: Picked): Purpose[] {
  return questions(screen)
    .map((question) => question.purpose)
    .filter((purpose) => !picked[purpose])
}

export async function save({ screen, submissionId }: Shown, picked: Picked, client: string) {
  await ask(SaveAnswersDocument, {
    input: {
      submissionId,
      textVersion: screen.textVersion,
      client,
      answers: questions(screen).map(({ purpose }) => ({ purpose, answer: picked[purpose]! })),
    },
  })
}
