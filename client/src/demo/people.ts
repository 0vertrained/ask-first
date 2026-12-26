/** The made-up people of the demo and the sign in without a password. Plain REST, apart from the real contract. */
export type DemoPerson = { id: string; name: string; testGroup: 'A' | 'B' }

/** What makes each of them worth a look. The server knows it as region, kind and language. */
export const ABOUT: Record<string, string> = {
  owen: 'London. Nothing is on without a yes.',
  carmen: 'Los Angeles. A no counts at any time.',
  theo: 'Los Angeles. A child, never asked.',
  sam: 'Austin. No rule known, so the strictest.',
  anna: 'Berlin. Same rule, in German.',
  lucia: 'Madrid. Same rule, in Spanish.',
}

/** Somebody who started over is a new person with a longer id, like owen-3f2a. */
export const originalOf = (person: DemoPerson) => person.id.split('-')[0]!

export async function getPeople(): Promise<DemoPerson[]> {
  return (await fetch('/demo/people')).json()
}

export async function whoAmI(): Promise<DemoPerson | null> {
  const response = await fetch('/demo/me')
  return response.status === 200 ? response.json() : null
}

export async function signIn(person: string, startOver = false, group?: 'A' | 'B'): Promise<DemoPerson> {
  const response = await fetch('/demo/sign-in', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ person, startOver, group }),
  })
  return response.json()
}
