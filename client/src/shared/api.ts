import type { TypedDocumentString } from '../generated/graphql'

/** Something the server won't do. GraphQL answers with status 200 even then, and puts the reason in "errors". */
export class Refused extends Error {
  constructor(
    readonly code: string,
    message: string,
  ) {
    super(message)
  }
}

let demoSignal = false

/** The switch on the demo page. Browsers with Global Privacy Control send their own header, which a page can't. */
export function sendDemoSignal(on: boolean) {
  demoSignal = on
}

/** Sends one query and returns its data, typed from the schema. */
export async function ask<Result, Variables>(
  query: TypedDocumentString<Result, Variables>,
  variables: Variables,
): Promise<Result> {
  const response = await fetch('/graphql', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...(demoSignal ? { 'Demo-GPC': '1' } : {}) },
    body: JSON.stringify({ query: query.toString(), variables }),
  })
  if (!response.ok) throw new Error(`The server answered ${response.status}`)
  const { data, errors } = await response.json()
  if (errors?.length) {
    const { message, extensions } = errors[0]
    // Without a code it isn't a decision of the server but an accident, like a lost connection.
    const code = extensions?.code
    throw code && code !== 'INTERNAL' ? new Refused(code, message) : new Error(message)
  }
  return data
}
