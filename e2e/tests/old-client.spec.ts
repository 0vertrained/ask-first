import { expect, test } from '@playwright/test'
import { be, graphql, openTv, record, screen, showing } from './halfmoon'

// A second server runs beside the first. It is one version ahead and sends a kind of part, Facts, that
// neither client has ever heard of. The clients are the ones of today, unchanged.

const tomorrow = process.env.TOMORROW_URL ?? ''
const sentence = 'Halfmoon asks you this, nobody else.'

test.skip(!tomorrow, 'needs a server from the future, see compose.test.yaml')

test('the newer server really sends something new', async ({ request }) => {
  await be(request, 'owen', 'A', tomorrow)
  const { data } = await graphql(request, '{ screen(name: OPENING) { parts { __typename } } }', tomorrow)
  expect(data.screen.parts.map((part: { __typename: string }) => part.__typename)).toContain('Facts')
})

test("today's web page shows the words of the new part, and answering still works", async ({ page }) => {
  await be(page.request, 'owen', 'A', tomorrow)
  await page.goto(tomorrow)
  await expect(screen(page).getByText(sentence)).toBeVisible()

  for (const half of await screen(page).locator('[data-answer="NO"]').all()) await half.click()
  await screen(page).getByRole('button', { name: 'Save my answers' }).click()
  await showing(page, 'FOOTER')
  expect(await record(page.request, tomorrow)).toHaveLength(2)
})

test("today's TV shows the words of the new part, and answering still works", async ({ page }) => {
  await be(page.request, 'owen', 'B', tomorrow)
  await openTv(page, tomorrow)
  await expect(page.getByText(sentence)).toBeVisible()

  for (const key of ['ArrowRight', 'ArrowDown', 'ArrowRight', 'ArrowDown', 'Enter']) await page.keyboard.press(key)
  await showing(page, 'FOOTER')
  expect(await record(page.request, tomorrow)).toHaveLength(2)
})
