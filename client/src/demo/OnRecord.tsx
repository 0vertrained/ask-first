import type { LookBehindQuery } from '../generated/graphql'

const REGION = { EU: 'EU', UK: 'UK', CALIFORNIA: 'California', ELSEWHERE: 'Elsewhere' }

const day = new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric' })
const time = new Intl.DateTimeFormat('en-US', { timeStyle: 'medium' })

/** Everything stored about the person, and a way to take it along. */
export function OnRecord({ entries, name }: { entries: LookBehindQuery['myRecord']; name: string }) {
  if (entries.length === 0) {
    return <p>Nothing yet. {name}'s first answer will show up here with everything needed to prove it later.</p>
  }
  return (
    <>
      <div className="table" tabIndex={0} role="region" aria-label={`Answers stored about ${name}`}>
        <table>
          <thead>
            <tr>
              <th scope="col">Answer</th>
              <th scope="col">Question, in the words of the day</th>
              <th scope="col">When</th>
              <th scope="col">From</th>
              <th scope="col">Words</th>
              <th scope="col">Rules</th>
              <th scope="col">Group</th>
            </tr>
          </thead>
          <tbody>
            {entries.map((entry) => (
              <tr key={entry.savedAt + entry.purpose}>
                <td>
                  <b>{entry.answer === 'YES' ? 'Yes' : 'No'}</b>
                </td>
                {entry.question ? (
                  <td lang={entry.language ?? undefined}>{entry.question}</td>
                ) : (
                  <td>Nobody asked. Global Privacy Control said no to sharing.</td>
                )}
                <td>
                  {day.format(new Date(entry.savedAt))}, {time.format(new Date(entry.savedAt))}
                </td>
                <td>{entry.cameFrom === 'PERSON' ? entry.client : 'the browser'}</td>
                <td>{entry.question ? `${entry.language} ${entry.textVersion}` : 'none'}</td>
                <td>{REGION[entry.region]}</td>
                <td>{entry.testGroup ?? 'none'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <p>
        <a href="/my-record.json" download>
          Download it as a file
        </a>
      </p>
    </>
  )
}
