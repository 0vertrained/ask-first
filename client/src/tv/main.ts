import '@fontsource-variable/atkinson-hyperlegible-next'
import './tv.css'
import type { Action, Answer, ScreenName } from '../generated/graphql'
import { FILMS } from '../shared/films'
import {
  everything,
  getScreen,
  pickedBefore,
  save,
  unanswered,
  whyNoScreen,
  type Part,
  type PartOf,
  type Picked,
  type Shown,
} from '../shared/screen'

// A second client: no React, a remote control instead of a mouse, and not a line on the server for it.
// It draws the same parts in its own way.

const CLIENT = 'tv 1.0'
const tv = document.getElementById('tv')!
const ring = document.getElementById('ring')!

let shown: Shown | null = null
let picked: Picked = {}
let before: ScreenName = 'OPENING'
/** Where the remote is. */
let here: HTMLElement | undefined

const drawings: { [Name in Part['__typename']]: (part: PartOf<Name>) => HTMLElement } = {
  Heading: (part) => element(part.level === 1 ? 'h1' : 'h2', part.text),
  Text: (part) => element('p', part.text),
  Choice: drawChoice,
  Button: (part) => pressable(part.label, () => press(part.action)),
  Link: (part) => pressable(part.label, () => go(part.opens, picked)),
}

/** A part from a newer server has no drawing here. Then it says itself in words. */
function draw(part: Part): HTMLElement {
  const drawing = drawings[part.__typename] as ((part: Part) => HTMLElement) | undefined
  return drawing ? drawing(part) : element('p', (part as Part).inWords)
}

/**
 * A question is one stop for the remote, with a switch that rests in the middle. Left and right are both
 * one press away. If the remote started on yes, no would take a press more.
 */
function drawChoice(part: PartOf<'Choice'>): HTMLElement {
  const row = element('section')
  const question = element('h2', part.question)
  question.id = `question-${part.id}`
  const missing = element('p')
  missing.className = 'missing'

  const answers = element('div')
  answers.className = 'halves'
  answers.tabIndex = 0
  answers.dataset.purpose = part.purpose
  answers.setAttribute('role', 'radiogroup')
  answers.setAttribute('aria-labelledby', question.id)
  const options = part.options.map((option) => {
    const half = element('div', option.label)
    half.id = `${part.id}-${option.answer}`
    half.dataset.answer = option.answer
    half.setAttribute('role', 'radio')
    half.addEventListener('click', () => pick(option.answer))
    return half
  })
  answers.append(...options)

  function pick(answer?: Answer) {
    if (answer) picked[part.purpose] = answer
    const index = part.options.findIndex((option) => option.answer === picked[part.purpose])
    answers.dataset.rests = ['left', 'right'][index] ?? 'middle'
    options.forEach((half, i) => half.setAttribute('aria-checked', String(i === index)))
    if (index >= 0) {
      answers.setAttribute('aria-activedescendant', options[index]!.id)
      missing.textContent = ''
    }
  }
  answers.addEventListener('left', () => pick(part.options[0]!.answer))
  answers.addEventListener('right', () => pick(part.options.at(-1)!.answer))
  answers.addEventListener('missing', () => (missing.textContent = part.ifMissing))
  pick()

  row.append(question, ...part.details.map((line) => element('p', line)), answers, missing)
  return row
}

function press(action: Action) {
  if (!shown) return
  if (action === 'BACK') shown.screen.name === 'DETAILS' ? go(before, picked) : go('OPENING')
  if (action === 'SAVE') saveAndGoOn(picked)
  if (action === 'YES_TO_ALL') saveAndGoOn(everything(shown.screen, 'YES'))
  if (action === 'NO_TO_ALL') saveAndGoOn(everything(shown.screen, 'NO'))
}

async function saveAndGoOn(answers: Picked) {
  const missing = unanswered(shown!.screen, answers).map((purpose) => question(purpose))
  if (missing.length > 0) {
    missing.forEach((question) => question?.dispatchEvent(new Event('missing')))
    stand(missing[0]!)
    return
  }
  try {
    await save(shown!, answers, CLIENT)
  } catch {
    say(shown!.screen.ifSavingFails)
    return
  }
  await go('OPENING')
}

async function go(name: ScreenName, keep: Picked = {}) {
  if (shown) before = shown.screen.name
  try {
    // Nothing to ask means the home page, and the server fills the lines at its bottom.
    shown = (await getScreen(name)) ?? (await getScreen('FOOTER'))
  } catch (error) {
    console.error(error)
    shown = null
    tv.replaceChildren(element('h1', 'Halfmoon'))
    say(whyNoScreen(error))
    return
  }
  const { screen } = shown!
  picked = { ...pickedBefore(screen), ...keep }
  document.body.dataset.screen = screen.name
  tv.lang = screen.language
  tv.replaceChildren(...(screen.name === 'FOOTER' ? [element('h1', 'Halfmoon'), films()] : []), ...screen.parts.map(draw))
  stand(stops()[0])
  // When the TV hangs on the demo page, that page wants to know what is on it.
  if (parent !== window) parent.postMessage({ tvShows: screen.name }, location.origin)
}

/** Everything the remote can stop at, from top to bottom. */
function stops(): HTMLElement[] {
  return [...tv.querySelectorAll<HTMLElement>('.halves, button')]
}

function question(purpose: string) {
  return tv.querySelector<HTMLElement>(`[data-purpose="${purpose}"]`)
}

/** Moves the remote to a stop. The ring glides there, so the eye can follow it from a sofa. */
function stand(stop: HTMLElement | undefined | null) {
  if (!stop) return
  here = stop
  if (document.hasFocus()) stop.focus({ preventScroll: true })
  // Not scrollIntoView, because that would also move the page this TV may hang on.
  const middle = stop.getBoundingClientRect()
  scrollTo({ top: scrollY + middle.top - (innerHeight - middle.height) / 2 })
  const { left, top, width, height } = stop.getBoundingClientRect()
  Object.assign(ring.style, {
    left: `${left + scrollX}px`,
    top: `${top + scrollY}px`,
    width: `${width}px`,
    height: `${height}px`,
  })
}

document.addEventListener('keydown', (event) => {
  const all = stops()
  const keys: Record<string, () => void> = {
    ArrowUp: () => stand(all[all.indexOf(here!) - 1]),
    ArrowDown: () => stand(all[all.indexOf(here!) + 1]),
    ArrowLeft: () => here?.dispatchEvent(new Event('left')),
    ArrowRight: () => here?.dispatchEvent(new Event('right')),
    Enter: () => here?.click(),
  }
  if (!keys[event.key]) return
  event.preventDefault()
  keys[event.key]!()
})
addEventListener('resize', () => stand(here))
tv.addEventListener('focusin', (event) => event.target !== here && stand(event.target as HTMLElement))

function films(): HTMLElement {
  const row = element('ul')
  row.lang = 'en'
  for (const { title, file } of FILMS) {
    const film = element('li')
    const poster = new Image()
    poster.src = `/films/${file}.svg`
    poster.alt = title
    film.append(poster)
    row.append(film)
  }
  return row
}

function say(words: string) {
  tv.querySelector('.trouble')?.remove()
  const trouble = element('p', words)
  trouble.className = 'trouble'
  trouble.setAttribute('role', 'alert')
  tv.append(trouble)
}

function pressable(label: string, onPress: () => void): HTMLElement {
  const button = element('button', label)
  button.addEventListener('click', onPress)
  return button
}

function element(tag: string, text = ''): HTMLElement {
  const made = document.createElement(tag)
  made.textContent = text
  return made
}

document.fonts.ready.then(() => go('OPENING'))
