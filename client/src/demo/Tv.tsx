import { useEffect, useRef } from 'react'
import type { ScreenName } from '../generated/graphql'

const KEYS = [
  { key: 'ArrowUp', name: 'Up', glyph: '▲' },
  { key: 'ArrowLeft', name: 'Left', glyph: '◀' },
  { key: 'Enter', name: 'OK', glyph: 'OK' },
  { key: 'ArrowRight', name: 'Right', glyph: '▶' },
  { key: 'ArrowDown', name: 'Down', glyph: '▼' },
]

/** The second client on the wall. It is the page tv.html, and the remote only sends it key presses. */
export function Tv({ onShow }: { onShow: (name: ScreenName) => void }) {
  const tv = useRef<HTMLIFrameElement>(null)

  useEffect(() => {
    const listen = (event: MessageEvent) => {
      if (event.origin === location.origin && event.data?.tvShows) onShow(event.data.tvShows)
    }
    addEventListener('message', listen)
    return () => removeEventListener('message', listen)
  }, [onShow])

  function press(key: string) {
    tv.current?.contentDocument?.dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true }))
  }

  return (
    <div className="tv-set">
      <iframe ref={tv} src="/tv.html" title="Halfmoon on a TV" />
      <div className="remote" role="group" aria-label="Remote control">
        {KEYS.map(({ key, name, glyph }) => (
          <button key={key} type="button" data-key={key} aria-label={name} onClick={() => press(key)}>
            {glyph}
          </button>
        ))}
      </div>
    </div>
  )
}
