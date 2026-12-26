import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: 'tests',
  fullyParallel: true,
  workers: 4,
  timeout: 20_000,
  expect: { timeout: 5_000 },
  reporter: 'list',
  use: {
    baseURL: process.env.TODAY_URL ?? 'http://localhost:4100',
    contextOptions: { reducedMotion: 'reduce' },
  },
})
