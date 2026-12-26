import { useCallback, useEffect, useState } from 'react'
import { LookBehindDocument, type LookBehindQuery, type ScreenName } from '../generated/graphql'
import { ask, sendDemoSignal } from '../shared/api'
import { Halfmoon } from '../web/Halfmoon'
import { Avatar } from './Avatar'
import { Frame } from './Frame'
import { OnRecord } from './OnRecord'
import { Pair } from './Pair'
import { ABOUT, getPeople, originalOf, signIn, whoAmI, type DemoPerson } from './people'
import { Refused } from './Refused'
import { RightNow } from './RightNow'
import { Sent } from './Sent'
import { Tv } from './Tv'

/** The demo page: choose who you are, use the screen, and look at what is behind it. */
export function Page() {
  const [people, setPeople] = useState<DemoPerson[]>([])
  const [me, setMe] = useState<DemoPerson | null>(null)
  const [device, setDevice] = useState<'web' | 'tv'>('web')
  const [signal, setSignal] = useState(false)
  const [behind, setBehind] = useState<LookBehindQuery | null>(null)
  // Pointing at the list marks the part on the screen. Using the screen only marks the line in the list.
  const [onList, setOnList] = useState<string | null>(null)
  const [onScreen, setOnScreen] = useState<string | null>(null)

  useEffect(() => {
    getPeople().then(setPeople)
    whoAmI().then(async (current) => setMe(current ?? (await signIn('owen'))))
  }, [])

  // The clients ask for their screens themselves. This asks once more, for everything around them.
  const lookBehind = useCallback((name: ScreenName) => {
    setOnList(null)
    setOnScreen(null)
    ask(LookBehindDocument, { name }).then(setBehind)
  }, [])

  /** Only the browser on the web sends the signal. A TV has none, so the panels don't send it either while it is on. */
  function change(next: { signal?: boolean; device?: 'web' | 'tv' }) {
    const now = { signal, device, ...next }
    sendDemoSignal(now.signal && now.device === 'web')
    setSignal(now.signal)
    setDevice(now.device)
  }

  const name = me?.name ?? 'Somebody'
  const screen = behind?.screen
  // Another person, another start or another signal is a new visit, so the client begins again.
  const visit = me && `${me.id} ${signal}`

  return (
    <>
      <main className="wall stage" data-device={device}>
        <header>
          <p className="project">
            <svg viewBox="0 0 20 20" aria-hidden="true">
              <circle cx="10" cy="10" r="9" />
              <path d="M10 1a9 9 0 0 1 0 18z" />
            </svg>
            Ask First
          </p>
          <h1>Consent screens that don't lean towards yes</h1>
          <p className="lead">
            The server picks a screen for each person and counts the presses before it sends it. If no is harder than
            yes, it isn't sent.
          </p>
        </header>

        <section className="who" aria-labelledby="who">
          <h2 id="who">Be one of these people</h2>
          <div className="people" role="radiogroup" aria-labelledby="who">
            {people.map((person) => (
              <label key={person.id}>
                <input
                  type="radio"
                  name="person"
                  checked={me !== null && originalOf(me) === person.id}
                  onChange={() => signIn(person.id).then(setMe)}
                />
                <Avatar id={person.id} />
                <span>
                  <b>{person.name}</b>
                  <span className="about">{ABOUT[person.id]}</span>
                </span>
              </label>
            ))}
          </div>
        </section>

        <section className="device" aria-label={`What ${name} sees`}>
          <Pair
            label="Seen on"
            value={device}
            options={[
              { value: 'web', text: 'The web' },
              { value: 'tv', text: 'A TV' },
            ]}
            onChange={(device) => change({ device })}
          />
          {visit && device === 'web' && (
            <Frame arriving>
              <Halfmoon key={visit} onShow={lookBehind} pointedAt={onList} onPoint={setOnScreen} />
            </Frame>
          )}
          {visit && device === 'tv' && <Tv key={visit} onShow={lookBehind} />}
          <p className="caption" data-testid="presses">
            {screen?.presses ? (
              <>
                <b>
                  {screen.presses.yes} presses for yes, {screen.presses.no} for no.
                </b>{' '}
                The server counted them before it sent this.
              </>
            ) : (
              'Nothing is asked here. The home page is the client’s own, and the server only sends the lines at its bottom.'
            )}
          </p>
        </section>

        <section className="options" aria-labelledby="options">
          <h2 id="options">Change something</h2>
          <label className="signal">
            <input type="checkbox" role="switch" checked={signal} onChange={(event) => change({ signal: event.target.checked })} />
            <span>
              <b>Browser asks not to share data</b>
              <span className="about">It sends Global Privacy Control. In California that is a no.</span>
            </span>
          </label>
          <Pair
            label="Two ways to ask, for the test"
            value={me?.testGroup}
            options={[
              { value: 'A', text: 'A, details behind a link' },
              { value: 'B', text: 'B, details on the screen' },
            ]}
            onChange={(group) => me && signIn(me.id, true, group).then(setMe)}
          />
          <button type="button" className="wall-button" onClick={() => me && signIn(me.id, true, me.testGroup).then(setMe)}>
            Start over as a new {name}
          </button>
        </section>

        <section className="behind" aria-labelledby="sent">
          <h2 id="sent">What the server sent</h2>
          {screen && (
            <>
              <p className="about">
                Screen {screen.name}, words {screen.language} {screen.textVersion}, test group {screen.testGroup}.
                {device === 'web' && ' Point at a line to find it on the screen.'}
              </p>
              <Sent parts={screen.parts} pointedAt={onScreen ?? onList} onPoint={setOnList} />
            </>
          )}
        </section>
      </main>

      {behind && (
        <div className="floor">
          <section aria-labelledby="now">
            <h2 id="now">What is on for {name}</h2>
            <RightNow settings={behind.settings} name={name} />
          </section>
          <section aria-labelledby="record">
            <h2 id="record">What is stored about {name}</h2>
            <OnRecord entries={behind.myRecord} name={name} />
            <p className="note">
              Answers are only ever added. The server's own database user isn't allowed to change or delete one.
            </p>
          </section>
        </div>
      )}

      <section className="wall gallery" aria-labelledby="refused">
        <h2 id="refused">Five screens the server refuses to send</h2>
        <p className="lead">
          Each leans towards yes in its own way, so it hangs crooked. When the project is built, the same check runs
          over every screen there can be, and one unfair screen stops the build.
        </p>
        <Refused />
      </section>

      <footer>Halfmoon doesn't exist and everybody here is made up. This isn't legal advice.</footer>
    </>
  )
}
