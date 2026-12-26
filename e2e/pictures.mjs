// Takes the pictures for the README from a running server. "make pictures" runs it.
import { chromium } from '@playwright/test'

const server = process.env.TODAY_URL ?? 'http://localhost:4100'
const browser = await chromium.launch()

async function visit(person, group, viewport = { width: 1440, height: 900 }) {
  const context = await browser.newContext({ baseURL: server, viewport, deviceScaleFactor: 1.5, reducedMotion: 'reduce' })
  await context.request.post('/demo/sign-in', { data: { person, startOver: true, group } })
  const page = await context.newPage()
  await page.goto('/')
  await page.locator('.sent').waitFor()
  await page.evaluate(() => document.fonts.ready)
  return page
}

const web = await visit('owen', 'A')
await web.screenshot({ path: '/pictures/web.png' })

const tv = await visit('owen', 'A')
await tv.getByRole('radio', { name: 'A TV' }).check()
await tv.frameLocator('iframe').locator('.halves').first().waitFor()
await tv.getByRole('button', { name: 'Right' }).click()
await tv.getByRole('button', { name: 'Down' }).click()
await tv.waitForTimeout(300)
await tv.locator('.tv-set iframe').screenshot({ path: '/pictures/tv.png' })

const refused = await visit('owen', 'A', { width: 1440, height: 1000 })
await refused.getByRole('button', { name: 'Set it straight' }).nth(1).click()
await refused.locator('.gallery').screenshot({ path: '/pictures/refused.png' })

const ledger = await visit('carmen', 'A')
await ledger.getByRole('switch').check()
await ledger.locator('.home-footer .link').click()
await ledger.locator('[data-screen="CHOICES"] [data-answer="YES"]').click()
await ledger.locator('.device .button[data-weight="STRONG"]').click()
await ledger.locator('[data-screen="FOOTER"]').waitFor()
await ledger.waitForTimeout(500) // The page goes to the new title first.
await ledger.locator('.floor').screenshot({ path: '/pictures/record.png' })

await browser.close()
console.log('Pictures are in docs/pictures')
