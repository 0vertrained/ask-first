/** Two halves and an angle. That is enough to tell six people apart. */
const HALVES: Record<string, [left: string, right: string, turn: number]> = {
  owen: ['#f6e7b4', '#6ba4b1', -24],
  carmen: ['#f39a83', '#dd5f4d', 32],
  theo: ['#f6c667', '#6ba573', 90],
  sam: ['#dbe4ec', '#4d679a', -62],
  anna: ['#f8d98d', '#6d6192', 14],
  lucia: ['#fbe9d0', '#c98039', 58],
}

export function Avatar({ id }: { id: string }) {
  const [left, right, turn] = HALVES[id] ?? ['#fff', '#a9bcbd', 0]
  return (
    <svg className="avatar" viewBox="0 0 40 40" aria-hidden="true">
      <g transform={`rotate(${turn} 20 20)`}>
        <path d="M20 0a20 20 0 0 0 0 40z" fill={left} />
        <path d="M20 0a20 20 0 0 1 0 40z" fill={right} />
      </g>
    </svg>
  )
}
