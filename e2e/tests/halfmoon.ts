import { expect, type APIRequestContext, type Locator, type Page } from '@playwright/test'

export type Group = 'A' | 'B'
export type Answer = 'YES' | 'NO'

/** Signs in as a new person who is just like the given one, so that tests can run side by side. */
export async function be(request: APIRequestContext, person: string, group: Group = 'A', server = ''): Promise<string> {
  const response = await request.post(`${server}/demo/sign-in`, { data: { person, startOver: true, group } })
  return (await response.json()).id
}

export async function graphql(request: APIRequestContext, query: string, server = '') {
  return (await request.post(`${server}/graphql`, { data: { query } })).json()
}

export async function record(request: APIRequestContext, server = '') {
  const { data } = await graphql(request, '{ myRecord { purpose answer cameFrom client } }', server)
  return data.myRecord as { purpose: string; answer: Answer; cameFrom: string; client: string }[]
}

/** The screen as the person sees it, without the demo page around it. */
export const screen = (page: Page) => page.locator('.device .halfmoon')

export async function openWeb(page: Page) {
  await page.goto('/')
  await expect(screen(page).locator('.screen')).toBeVisible()
}

export async function openTv(page: Page, server = '') {
  await page.goto(`${server}/tv.html`)
  await expect(page.locator('h1')).toBeVisible()
}

export const showing = (page: Page, name: string) => expect(page.locator(`[data-screen="${name}"]`)).toBeVisible()

/** Answers every question the same way, saves, and says how many presses that took. */
export async function answerAll(screen: Locator, answer: Answer): Promise<number> {
  let presses = 0
  await expect(screen.locator('.half').first()).toBeVisible()
  for (const half of await screen.locator(`[data-answer="${answer}"]`).all()) {
    await half.click()
    presses++
  }
  await screen.locator('.button[data-weight="STRONG"]').click()
  return presses + 1
}
