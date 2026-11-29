import { defineConfig, devices } from '@playwright/test';

// Runs against the real stack (Caddy → app → PostgreSQL) started by scripts/e2e.sh, at phone size because that is where the app is used.
export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  timeout: 120_000,
  // On CI the github reporter turns each failure into a public annotation; job logs need a login to read.
  reporter: process.env.CI ? [['github'], ['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'https://localhost:18443',
    // Caddy's internal CA is not trusted by the test browser.
    ignoreHTTPSErrors: true,
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    // A fading notification is half transparent, and axe scanning it mid-fade reported 3.4:1 on CI.
    reducedMotion: 'reduce',
  },
  projects: [{ name: 'phone', use: { ...devices['Pixel 7'], channel: 'chrome' } }],
});
