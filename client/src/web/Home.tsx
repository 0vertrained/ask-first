import { FILMS } from '../shared/films'
import type { Part } from '../shared/screen'
import { Parts } from './DrawPart'

/** The home page. Only the lines at the bottom come from the server. */
export function Home({ footer }: { footer: Part[] }) {
  return (
    <>
      <h2 className="visually-hidden" tabIndex={-1}>
        Halfmoon
      </h2>
      <ul className="films" lang="en">
        {FILMS.map(({ title, file }) => (
          <li key={file}>
            <img src={`/films/${file}.svg`} alt="" width="240" height="320" />
            <span>{title}</span>
          </li>
        ))}
      </ul>
      <div className="home-footer">
        <Parts parts={footer} />
      </div>
    </>
  )
}
