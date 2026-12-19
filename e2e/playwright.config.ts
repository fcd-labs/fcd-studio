import { defineConfig, devices } from '@playwright/test';

// Runs inside the Docker network of the deployed environment (fcd ci: step End-to-end tests).
export default defineConfig({
  testDir: './tests',
  outputDir: '/tmp/test-results',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [['list']],
  use: {
    baseURL: process.env.BASE_URL ?? 'http://studio-frontend:8080',
    trace: 'off',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
});
