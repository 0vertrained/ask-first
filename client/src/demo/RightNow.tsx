import type { LookBehindQuery, Purpose, Why } from '../generated/graphql'

const PURPOSE: Record<Purpose, (name: string) => string> = {
  ADS: (name) => `Telling ad partners what ${name} watches`,
  MEASUREMENT: (name) => `Counting which buttons ${name} presses`,
}

const WHY: Record<Why, (name: string) => string> = {
  NEVER_FOR_CHILDREN: () => "This is a child's profile. It is never asked and always off.",
  NOT_ANSWERED_YET: (name) => `${name} hasn't answered yet, and nothing is on without a yes.`,
  WORDS_HAVE_CHANGED: (name) => `The question has changed since ${name} answered, so it is asked again.`,
  SAID_YES: (name) => `${name} said yes.`,
  SAID_NO: (name) => `${name} said no.`,
  BROWSER_SAID_NO: () => 'The browser said no, with Global Privacy Control.',
  ON_UNTIL_NO: () => 'In California this is on until somebody says no.',
}

export function RightNow({ settings, name }: { settings: LookBehindQuery['settings']; name: string }) {
  return (
    <dl className="settings">
      {settings.map(({ purpose, on, why }) => (
        <div key={purpose} data-purpose={purpose} data-on={on}>
          <dt>{PURPOSE[purpose](name)}</dt>
          <dd>
            <b>{on ? 'On' : 'Off'}</b>
            <span>{WHY[why](name)}</span>
          </dd>
        </div>
      ))}
    </dl>
  )
}
