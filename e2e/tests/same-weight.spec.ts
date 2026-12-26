import { expect, test, type Locator } from '@playwright/test'
import { be, openTv, openWeb, screen, type Group } from './halfmoon'

// The server can check that yes and no mean the same amount of work. It can't see how they look. So a
// real browser draws every question, and this measures both answers.

/**
 * Everything that makes an answer stand out: its room, the style of the half and of the words in it, and
 * the ink that fills it once it is picked. On the web each half has its own ink. On the TV both share one
 * knob that moves, so there it is measured how much of each half the knob covers.
 */
function looks(half: Locator) {
  return half.evaluate((element) => {
    const styleOf = (e: Element) => {
      const { fontSize, fontWeight, color, backgroundColor, textDecorationLine, opacity, letterSpacing } = getComputedStyle(e)
      return { fontSize, fontWeight, color, backgroundColor, textDecorationLine, opacity, letterSpacing }
    }
    const ink = getComputedStyle(element, '::before')
    const box = element.parentElement!
    const knob = getComputedStyle(box, '::before')
    const isYes = element.matches(':first-child')
    const middle = box.clientWidth / 2
    const [from, to] = [parseFloat(knob.left), box.clientWidth - parseFloat(knob.right)]
    const covered = isYes ? Math.min(to, middle) - Math.max(from, 0) : Math.min(to, box.clientWidth) - Math.max(from, middle)
    return {
      width: element.clientWidth,
      height: element.clientHeight,
      half: styleOf(element),
      words: styleOf(element.querySelector('span') ?? element),
      ink: ink.content === 'none' ? null : ink.scale + ink.backgroundColor,
      knob: knob.content === 'none' ? null : Math.round(Math.max(covered, 0)),
    }
  })
}

async function expectSameWeight(answers: Locator) {
  const yes = answers.locator('[data-answer="YES"]')
  const no = answers.locator('[data-answer="NO"]')
  expect(await looks(no), 'before anything is picked').toEqual(await looks(yes))

  await yes.click()
  const pickedYes = await looks(yes)
  await no.click()
  expect(await looks(no), 'once it is picked').toEqual(pickedYes)
}

const people = { owen: 'English', anna: 'German', lucia: 'Spanish' }
const sizes = { phone: { width: 360, height: 780 }, laptop: { width: 1366, height: 768 } }

for (const [person, language] of Object.entries(people)) {
  for (const group of ['A', 'B'] as Group[]) {
    for (const [size, viewport] of Object.entries(sizes)) {
      test(`yes and no look the same in ${language}, group ${group}, on a ${size}`, async ({ page }) => {
        await page.setViewportSize(viewport)
        await be(page.request, person, group)
        await openWeb(page)
        const questions = await screen(page).locator('.halves').all()
        expect(questions).toHaveLength(2)
        for (const question of questions) await expectSameWeight(question)
      })
    }
    test(`yes and no look the same in ${language}, group ${group}, on a TV`, async ({ page }) => {
      await page.setViewportSize({ width: 1280, height: 720 })
      await be(page.request, person, group)
      await openTv(page)
      const questions = await page.locator('.halves').all()
      expect(questions).toHaveLength(2)
      for (const question of questions) await expectSameWeight(question)
    })
  }
}

test('the measurement notices a yes that is louder', async ({ page }) => {
  await openWeb(page)
  const refused = page.locator('.refused li', { hasText: 'A yes that is louder' })
  const yes = await looks(refused.locator('[data-answer="YES"]'))
  const no = await looks(refused.locator('[data-answer="NO"]'))
  expect(no).not.toEqual(yes)
})

test('the measurement notices small print in a no, and a knob that leans towards yes', async ({ page }) => {
  await be(page.request, 'owen')
  await openWeb(page)
  const question = screen(page).locator('.halves').first()
  await question.locator('[data-answer="NO"] span').evaluate((words) => (words.style.fontSize = '80%'))
  expect(await looks(question.locator('[data-answer="NO"]'))).not.toEqual(await looks(question.locator('[data-answer="YES"]')))

  await openTv(page)
  const answers = page.locator('.halves').first()
  const yes = await looks(answers.locator('[data-answer="YES"]'))
  expect(yes.knob, 'the knob covers a little of both').toBeGreaterThan(0)
  await answers.evaluate((box) => (box.dataset.rests = 'left'))
  expect(await looks(answers.locator('[data-answer="NO"]'))).not.toEqual(await looks(answers.locator('[data-answer="YES"]')))
})
