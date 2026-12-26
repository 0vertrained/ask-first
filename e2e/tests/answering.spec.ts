import { expect, test } from '@playwright/test'
import { answerAll, be, openTv, openWeb, record, screen, showing } from './halfmoon'

test('Owen in London is asked once, and his no is stored', async ({ page }) => {
  await be(page.request, 'owen')
  await openWeb(page)
  await showing(page, 'OPENING')
  await answerAll(screen(page), 'NO')
  await showing(page, 'FOOTER')

  await page.reload()
  await showing(page, 'FOOTER')
  expect(await record(page.request)).toMatchObject([
    { purpose: 'MEASUREMENT', answer: 'NO', cameFrom: 'PERSON', client: 'web 1.0' },
    { purpose: 'ADS', answer: 'NO', cameFrom: 'PERSON', client: 'web 1.0' },
  ])
})

test('nothing is stored while a question has no answer', async ({ page }) => {
  await be(page.request, 'owen')
  await openWeb(page)
  await screen(page).locator('[data-answer="YES"]').first().click()
  await screen(page).getByRole('button', { name: 'Save my answers' }).click()

  await expect(screen(page).getByText('Pick yes or no. Both answers are fine.')).toHaveCount(1)
  expect(await record(page.request)).toEqual([])
})

test('taking a yes back takes as many presses as giving it', async ({ page }) => {
  await be(page.request, 'owen')
  await openWeb(page)
  const giving = await answerAll(screen(page), 'YES')
  await showing(page, 'FOOTER')

  await screen(page).getByRole('button', { name: 'Your privacy choices' }).click()
  await showing(page, 'CHOICES')
  const takingBack = await answerAll(screen(page), 'NO')
  await showing(page, 'FOOTER')

  expect(takingBack).toBe(giving)
  await expect(page.locator('[data-purpose="ADS"][data-on="false"]')).toContainText('Owen said no.')
})

test('Carmen in California is not stopped, and can say no at any time', async ({ page }) => {
  await be(page.request, 'carmen')
  await openWeb(page)
  await showing(page, 'FOOTER')
  await expect(page.locator('[data-purpose="ADS"][data-on="true"]')).toBeVisible()

  await screen(page).getByRole('button', { name: 'Your privacy choices' }).click()
  await showing(page, 'CHOICES')
  await answerAll(screen(page), 'NO')
  await expect(page.locator('[data-purpose="ADS"][data-on="false"]')).toBeVisible()
})

test('Theo, a child, is never asked', async ({ page }) => {
  await be(page.request, 'theo')
  await openWeb(page)
  await showing(page, 'FOOTER')
  await screen(page).getByRole('button', { name: 'Your privacy choices' }).click()

  await expect(screen(page).getByRole('heading', { name: 'Nothing to choose here' })).toBeVisible()
  await expect(screen(page).locator('.half')).toHaveCount(0)
})

test('when the browser sends Global Privacy Control, that no also counts on the TV', async ({ browser }) => {
  const laptop = await browser.newContext({ extraHTTPHeaders: { 'Sec-GPC': '1' } })
  const id = await be(laptop.request, 'carmen')
  const page = await laptop.newPage()
  await openWeb(page)
  await expect(screen(page).getByText('Opt-out request honored')).toBeVisible()
  await expect(page.locator('[data-purpose="ADS"][data-on="false"]')).toBeVisible()

  const livingRoom = await browser.newContext()
  await livingRoom.request.post('/demo/sign-in', { data: { person: id, startOver: false } })
  const tv = await livingRoom.newPage()
  await openTv(tv)
  await expect(tv.getByText('Opt-out request honored')).toBeVisible()
})

test('an answer whose confirmation got lost is sent again and counts once', async ({ page }) => {
  await be(page.request, 'owen')
  await openWeb(page)
  // The first time, the server stores the answers but the page never hears back.
  let lost = false
  await page.route('**/graphql', async (route) => {
    if (!lost && route.request().postData()?.includes('SaveAnswers')) {
      lost = true
      await route.fetch()
      await route.abort()
    } else {
      await route.continue()
    }
  })
  await answerAll(screen(page), 'NO')
  await expect(screen(page).getByRole('alert').filter({ hasText: "won't count twice" })).toBeVisible()
  expect(await record(page.request)).toHaveLength(2)

  await screen(page).getByRole('button', { name: 'Save my answers' }).click()
  await showing(page, 'FOOTER')
  expect(await record(page.request)).toHaveLength(2)
})

test('changing a mind after a lost confirmation counts too', async ({ page }) => {
  await be(page.request, 'owen')
  await openWeb(page)
  let lost = false
  await page.route('**/graphql', async (route) => {
    if (!lost && route.request().postData()?.includes('SaveAnswers')) {
      lost = true
      await route.fetch()
      await route.abort()
    } else {
      await route.continue()
    }
  })
  await answerAll(screen(page), 'YES')
  await expect(screen(page).getByRole('alert').filter({ hasText: "won't count twice" })).toBeVisible()

  await answerAll(screen(page), 'NO')

  await showing(page, 'FOOTER')
  await expect(page.locator('[data-purpose="ADS"][data-on="false"]')).toContainText('Owen said no.')
  expect(await record(page.request)).toHaveLength(4)
})

test('an accident on the server is not taken for success', async ({ page }) => {
  await be(page.request, 'owen')
  await openWeb(page)
  await page.route('**/graphql', (route) =>
    route.request().postData()?.includes('SaveAnswers')
      ? route.fulfill({ status: 500, json: { status: 500, error: 'Internal Server Error' } })
      : route.continue(),
  )
  await answerAll(screen(page), 'NO')

  await expect(screen(page).getByRole('alert').filter({ hasText: "That didn't reach us" })).toBeVisible()
  await showing(page, 'OPENING')
})

test('when a yes is not taken, the person sees the screen of today and is told', async ({ page }) => {
  await be(page.request, 'owen')
  await openWeb(page)
  let asked = 0
  await page.route('**/graphql', (route) => {
    const body = route.request().postData() ?? ''
    if (body.includes('query GetScreen')) asked++
    return body.includes('SaveAnswers')
      ? route.fulfill({ json: { data: { saveAnswers: { yesNotTaken: ['ADS'] } } } })
      : route.continue()
  })
  await answerAll(screen(page), 'YES')

  await expect(screen(page).getByRole('alert').filter({ hasText: 'not every answer was saved' })).toBeVisible()
  await expect(screen(page).locator('input:checked'), 'nothing is carried over from the old screen').toHaveCount(0)
  await showing(page, 'OPENING')
  expect(asked).toBe(1)
  expect(await record(page.request)).toEqual([])
})

test('two tabs: a no still counts when the yes next to it comes too late', async ({ browser }) => {
  const oldTab = await browser.newPage()
  const id = await be(oldTab.request, 'carmen')
  await openWeb(oldTab)
  await screen(oldTab).getByRole('button', { name: 'Your privacy choices' }).click()
  await showing(oldTab, 'CHOICES')

  // Meanwhile she switches on Global Privacy Control, and the old tab sends it from now on.
  await oldTab.setExtraHTTPHeaders({ 'Sec-GPC': '1' })
  await screen(oldTab).locator('[data-purpose="ADS"] [data-answer="YES"]').click()
  await screen(oldTab).locator('[data-purpose="MEASUREMENT"] [data-answer="NO"]').click()
  await screen(oldTab).getByRole('button', { name: 'Save my answers' }).click()

  await expect(screen(oldTab).getByRole('alert').filter({ hasText: 'not every answer was saved' })).toBeVisible()
  await expect(screen(oldTab).getByText('Your browser asks us not to share your data')).toBeVisible()
  expect(id).toContain('carmen')
  expect(await record(oldTab.request)).toMatchObject([
    { purpose: 'MEASUREMENT', answer: 'NO', cameFrom: 'PERSON' },
    { purpose: 'ADS', answer: 'NO', cameFrom: 'BROWSER_SIGNAL' },
  ])
})

test('the page asks nobody but its own server for anything', async ({ page, baseURL }) => {
  const strangers: string[] = []
  const complaints: string[] = []
  page.on('request', (request) => request.url().startsWith(baseURL!) || strangers.push(request.url()))
  page.on('console', (message) => message.type() === 'error' && complaints.push(message.text()))
  page.on('pageerror', (error) => complaints.push(error.message))
  await be(page.request, 'owen')
  await openWeb(page)
  await answerAll(screen(page), 'YES')
  await showing(page, 'FOOTER')
  await page.getByRole('radio', { name: 'A TV' }).check()
  await expect(page.frameLocator('iframe').getByRole('heading', { name: 'Halfmoon' })).toBeVisible()

  expect(strangers).toEqual([])
  expect(complaints).toEqual([])
})

test('a screen the server refuses is not shown, and nothing is switched on', async ({ page }) => {
  await be(page.request, 'owen')
  await page.route('**/graphql', (route) =>
    route.request().postData()?.includes('query GetScreen')
      ? route.fulfill({ json: { data: null, errors: [{ message: 'unfair', extensions: { code: 'UNFAIR_SCREEN' } }] } })
      : route.continue(),
  )
  await page.goto('/')

  await expect(screen(page).getByRole('alert')).toHaveText(/can't be shown right now/)
  await expect(screen(page).locator('.half')).toHaveCount(0)
})
