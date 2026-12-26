import AxeBuilder from '@axe-core/playwright'
import { expect, test, type Page } from '@playwright/test'
import { be, openTv, openWeb, screen, showing, type Group } from './halfmoon'

// axe looks for what can be found by a machine: contrast, names, roles, order. It runs on every screen,
// in every language, for both ways of asking and on both clients.

async function expectNoProblems(page: Page, what: string) {
  const { violations } = await new AxeBuilder({ page }).analyze()
  expect(violations.map((v) => `${what}: ${v.id} at ${v.nodes.map((n) => n.target).join(', ')}`)).toEqual([])
}

const people = ['owen', 'carmen', 'theo', 'sam', 'anna', 'lucia']

for (const person of people) {
  for (const group of ['A', 'B'] as Group[]) {
    test(`every screen of ${person} in group ${group} on the web`, async ({ page }) => {
      await be(page.request, person, group)
      await openWeb(page)
      const first = await screen(page).locator('.screen').getAttribute('data-screen')
      await expectNoProblems(page, `${first}`)

      if (first === 'OPENING') {
        // Saving without an answer brings up the message for a missing one.
        await screen(page).locator('.button[data-weight="STRONG"]').click()
        await expect(screen(page).locator('.missing:not(:empty)')).toHaveCount(2)
        await expectNoProblems(page, 'OPENING with missing answers')
        for (const half of await screen(page).locator('[data-answer="NO"]').all()) await half.click()
        await screen(page).locator('.button[data-weight="STRONG"]').click()
        await showing(page, 'FOOTER')
        await expectNoProblems(page, 'home')
      }
      await screen(page).locator('.home-footer .link').click()
      await showing(page, 'CHOICES')
      await expectNoProblems(page, 'CHOICES')
      const details = screen(page).locator('.link')
      if (await details.count()) {
        await details.click()
        await showing(page, 'DETAILS')
        await expectNoProblems(page, 'DETAILS')
      }
    })

    test(`every screen of ${person} in group ${group} on a TV`, async ({ page }) => {
      await page.setViewportSize({ width: 1280, height: 720 })
      await be(page.request, person, group)
      await openTv(page)
      await expectNoProblems(page, 'first screen')
      if (await page.locator('[data-screen="OPENING"]').count()) {
        for (const half of await page.locator('[data-answer="YES"]').all()) await half.click()
        await expectNoProblems(page, 'OPENING with answers')
        await page.locator('button').last().click()
        await showing(page, 'FOOTER')
        await expectNoProblems(page, 'home')
      }
      await page.locator('button').first().click()
      await showing(page, 'CHOICES')
      await expectNoProblems(page, 'CHOICES')
    })
  }
}

test('the refused pictures, crooked and set straight, on a phone', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 780 })
  await openWeb(page)
  await expectNoProblems(page, 'crooked')
  const crooked = page.getByRole('button', { name: 'Set it straight' })
  while (await crooked.count()) await crooked.first().click()
  await expectNoProblems(page, 'straight')
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), 'no sideways scrolling').toBe(true)
})

test('everything works with a keyboard, and yes and no take the same keys', async ({ page }) => {
  await be(page.request, 'owen')
  await openWeb(page)
  const yes = screen(page).locator('[data-answer="YES"] input').first()
  const no = screen(page).locator('[data-answer="NO"] input').first()

  await screen(page).locator('h2').focus()
  await page.keyboard.press('Tab')
  await expect(yes, 'the question has the focus, but no answer is picked').toBeFocused()
  await expect(yes).not.toBeChecked()
  await page.keyboard.press('Space')
  await expect(yes).toBeChecked()
  await page.keyboard.press('ArrowRight')
  await expect(no).toBeChecked()

  await page.keyboard.press('Tab')
  await page.keyboard.press('ArrowRight')
  await page.keyboard.press('Tab')
  await page.keyboard.press('Tab')
  await page.keyboard.press('Enter')
  await showing(page, 'FOOTER')
  await expect(screen(page).locator('h2'), 'a screen reader goes on at the new title').toBeFocused()
})
