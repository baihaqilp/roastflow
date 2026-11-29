import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

// The dev server proxies the API so the browser sees one origin, as it does behind Caddy (ADR-029).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
    // Playwright specs need the running stack; they run with npm run e2e, not with the unit tests.
    exclude: ['e2e/**', 'node_modules/**'],
  },
});
