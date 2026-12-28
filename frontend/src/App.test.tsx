import { screen } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import App from './App'
import { renderWithQueryClient } from './test/renderWithQueryClient'

afterEach(() => {
  vi.unstubAllGlobals()
})

test('shows the app name and the skills page', async () => {
  vi.stubGlobal('fetch', vi.fn(async () => Response.json([{ id: 1, name: 'Java', category: 'Language' }])))

  renderWithQueryClient(<App />)

  expect(screen.getByRole('heading', { name: 'Interview Prep' })).toBeInTheDocument()
  expect(await screen.findByRole('heading', { name: 'Skills' })).toBeInTheDocument()
})
