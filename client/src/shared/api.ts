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
  const { data, errors } = await response.json()
  if (errors?.length) {
    throw new Refused(errors[0].extensions?.code ?? 'UNKNOWN', errors[0].message)
  }
  return data
}
