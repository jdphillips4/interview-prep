import { QueryClientProvider } from '@tanstack/react-query'
import { render } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, vi } from 'vitest'
import type { Mock } from 'vitest'
import App from '../App'
import type { Job } from '../api/jobs'
import { createQueryClient } from '../queryClient'

export const ana = { id: 1, email: 'ana@example.com' }
export const job: Job = {
  id: 7,
  title: 'Backend Engineer',
  company: 'Acme',
  description: 'Java and SQL',
  createdAt: '2026-01-15T12:00:00Z',
  status: 'NEEDS_REVIEW',
  skills: [],
}

export function errorResponse(status: number, code: string, message: string, fields = {}) {
  return Response.json({ code, message, fields }, { status })
}

export const notLoggedIn = () => errorResponse(401, 'not_authenticated', 'Please log in.')
export const notFound = () => errorResponse(404, 'not_found', "We couldn't find that.")

type Handler = (init?: RequestInit) => Response | Promise<Response>

interface FakeServer {
  routes: Record<string, Handler>
  fetch: Mock<typeof fetch>
}

/** Stands in for the backend. Route keys look like "POST /api/auth/login". */
export const server: FakeServer = {
  routes: {},
  fetch: vi.fn<typeof fetch>(async (input, init) => {
    const key = `${init?.method ?? 'GET'} ${String(input)}`
    const handler = server.routes[key]
    if (!handler) throw new Error(`Unexpected request: ${key}`)
    return handler(init)
  }),
}

beforeEach(() => {
  server.fetch.mockClear()
  vi.stubGlobal('fetch', server.fetch)
  document.cookie = 'XSRF-TOKEN=test-token'
  server.routes = {
    'GET /api/me': notLoggedIn,
    'GET /api/jobs': () => Response.json([]),
    'GET /api/skills': () => Response.json([]),
  }
})

afterEach(() => {
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; max-age=0'
})

/** Opens the whole app at a URL, with the same settings as the real one. */
export function openApp(path = '/') {
  render(
    <QueryClientProvider client={createQueryClient()}>
      <MemoryRouter initialEntries={[path]}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}
