import { useId } from 'react'

type Props<Value extends string> = {
  label: string
  value: Value | undefined
  options: { value: Value; text: string }[]
  onChange: (value: Value) => void
}

/** A choice between two things, drawn as two halves like everything else. */
export function Pair<Value extends string>({ label, value, options, onChange }: Props<Value>) {
  const name = useId()
  return (
    <fieldset className="pair">
      <legend>{label}</legend>
      <div>
        {options.map((option) => (
          <label key={option.value}>
            <input type="radio" name={name} checked={option.value === value} onChange={() => onChange(option.value)} />
            <span>{option.text}</span>
          </label>
        ))}
      </div>
    </fieldset>
  )
}
