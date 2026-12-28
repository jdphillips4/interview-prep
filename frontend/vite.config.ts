import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // Fail instead of silently moving to another port.
    strictPort: true,
    // In development, pass API calls on to Spring Boot.
    proxy: { '/api': 'http://localhost:8080' },
  },
  test: {
    // Gives tests a simulated browser page to render into.
    environment: 'jsdom',
    setupFiles: './src/test/setup.ts',
  },
})
