import type { ReactNode } from 'react'

type Props = {
  /** A screen that leans towards yes hangs crooked. */
  leans?: boolean
  /** Swings once, like a picture that was just hung up. */
  arriving?: boolean
  children: ReactNode
}

/**
 * A picture frame on a nail, with a spirit level in its top rail. The bubble rests in the middle when
 * yes and no are equally easy. When a screen leans towards yes, no is uphill, and the bubble goes there.
 */
export function Frame({ leans = false, arriving = false, children }: Props) {
  return (
    <div className="hanging" data-leans={leans} data-arriving={arriving}>
      <svg className="wire" viewBox="0 0 100 10" preserveAspectRatio="none" aria-hidden="true">
        <path d="M5 10 50 .6 95 10" />
      </svg>
      <span className="nail" aria-hidden="true" />
      <div className="frame">
        <div className="rail" aria-hidden="true">
          <span className="vial">
            <span className="bubble" />
          </span>
        </div>
        {children}
      </div>
    </div>
  )
}
