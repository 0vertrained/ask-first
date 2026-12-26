import { expect, test, type Page } from '@playwright/test'
import { be, openTv, openWeb, record, screen, showing, type Answer } from './halfmoon'

/** Answers everything with the remote and counts the presses. */
async function withTheRemote(page: Page, answer: Answer): Promise<number> {
  let presses = 0
  const press = async (key: string) => {
    await page.keyboard.press(key)
    presses++
  }
  const last = page.getByRole('button', { name: 'Save my answers' })
  while (!(await last.evaluate((button) => button === document.activeElement))) {
    const onAQuestion = await page.evaluate(() => document.activeElement?.matches('.halves'))
    if (onAQuestion) await press(answer === 'YES' ? 'ArrowLeft' : 'ArrowRight')
    await press('ArrowDown')
  }
  await press('Enter')
  await showing(page, 'FOOTER')
  return presses
}

test('on the remote, yes and no take the same number of presses', async ({ browser }) => {
  const presses: number[] = []
  for (const answer of ['YES', 'NO'] as Answer[]) {
    const context = await browser.newContext()
    const page = await context.newPage()
    await be(page.request, 'owen')
    await openTv(page)
    presses.push(await withTheRemote(page, answer))
    expect(await record(page.request)).toMatchObject([
      { answer, client: 'tv 1.0' },
      { answer, client: 'tv 1.0' },
    ])
  }
  expect(presses[0]).toBe(presses[1])
})

test('nothing is picked until somebody picks it', async ({ page }) => {
  await be(page.request, 'owen')
  await openTv(page)
  await expect(page.locator('.halves[data-rests="middle"]')).toHaveCount(2)
  await expect(page.locator('[aria-checked="true"]')).toHaveCount(0)
})

test('the TV says everything the web page says', async ({ page }) => {
  await be(page.request, 'lucia', 'B')
  await openWeb(page)
  const web = await screen(page).locator('h2, h3, legend, li, p:not(:empty), .half span, button').allInnerTexts()
  await openTv(page)
  const tv = await page.locator('main').locator('h1, h2, p:not(:empty), [role="radio"], button').allInnerTexts()
  expect(tv.toSorted()).toEqual(web.toSorted())
})

test('the remote on the demo page works the TV next to it', async ({ page }) => {
  await be(page.request, 'owen')
  await openWeb(page)
  await page.getByRole('radio', { name: 'A TV' }).check()
  const tv = page.frameLocator('iframe[title="Halfmoon on a TV"]')
  await expect(tv.getByRole('heading', { name: 'Your data, your choice' })).toBeVisible()

  await page.getByRole('button', { name: 'Right' }).click()

  await expect(tv.locator('.halves').first()).toHaveAttribute('data-rests', 'right')
})
