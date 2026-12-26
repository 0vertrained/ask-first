import { expect, test, type Locator } from '@playwright/test'
import { be, openTv, openWeb, screen, type Group } from './halfmoon'

// The server can check that yes and no mean the same amount of work. It can't see how they look. So a
// real browser draws every question, and this measures both answers.

const LOOKS = ['fontSize', 'fontWeight', 'color', 'backgroundColor', 'textDecorationLine', 'opacity', 'letterSpacing'] as const

/** Size and style of one answer, and the color of the ink behind it. */
function looks(half: Locator) {
  return half.evaluate((element, names) => {
    const style = getComputedStyle(element)
    const ink = getComputedStyle(element, '::before')
    return {
      // The room inside, because that is what the ink fills.
      width: element.clientWidth,
      height: element.clientHeight,
      ...Object.fromEntries(names.map((name) => [name, style[name]])),
      ink: ink.scale + ink.backgroundColor,
    }
  }, LOOKS)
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
