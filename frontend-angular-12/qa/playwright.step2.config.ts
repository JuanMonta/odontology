import { defineConfig, devices } from '@playwright/test';

// Config mínima para la verificación de la #2, ejecutada desde la carpeta qa/.
export default defineConfig({
  testDir: './',
  fullyParallel: false,
  workers: 1,
  use: {
    baseURL: 'http://127.0.0.1:8001/app/',
    trace: 'on-first-retry',
    video: 'retain-on-failure',
  },
  projects: [
    {
      name: 'chromium',
      use: { ...devices['Desktop Chrome'] },
    },
  ],
});