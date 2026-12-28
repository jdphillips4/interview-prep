import { QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import App from './App'
import { createQueryClient } from './queryClient'

const ana = { id: 1, email: 'ana@example.com' }
const notLoggedIn = () =>
  Response.json({ code: 'not_authenticated', message: 'Please log in.', fields: {} }, { status: 401 })

type Handler = (init?: RequestInit) => Response

/** Stands in for the backend. Keys look like "POST /api/auth/login". */
let routes: Record<string, Handler>
const fetchMock = vi.fn<typeof fetch>(async (input, init) => {
  const key = `${init?.method ?? 'GET'} ${String(input)}`
  const handler = routes[key]
  if (!handler) throw new Error(`Unexpected request: ${key}`)
  return handler(init)
})

beforeEach(() => {
  fetchMock.mockClear()
  vi.stubGlobal('fetch', fetchMock)
  document.cookie = 'XSRF-TOKEN=test-token'
  routes = {
    'GET /api/me': notLoggedIn,
    'GET /api/skills': () => Response.json([{ id: 1, name: 'Java', category: 'Language' }]),
  }
})

afterEach(() => {
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; max-age=0'
})

function openApp(path = '/') {
  render(
    <QueryClientProvider client={createQueryClient()}>
      <MemoryRouter initialEntries={[path]}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

function submitForm(button: string, email: string, password: string) {
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: email } })
  fireEvent.change(screen.getByLabelText('Password'), { target: { value: password } })
  fireEvent.click(screen.getByRole('button', { name: button }))
}

test('shows the app name and the skills page to a logged-in user', async () => {
  routes['GET /api/me'] = () => Response.json(ana)

  openApp()

  expect(screen.getByRole('heading', { name: 'Interview Prep' })).toBeInTheDocument()
  expect(await screen.findByRole('heading', { name: 'Skills' })).toBeInTheDocument()
  expect(screen.getByText('ana@example.com')).toBeInTheDocument()
})

test('sends a logged-out visitor to login without loading private data', async () => {
  openApp()

  expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument()
  expect(fetchMock).not.toHaveBeenCalledWith('/api/skills')
})

test('logging in sends the CSRF token and opens the skills page', async () => {
  routes['POST /api/auth/login'] = () => Response.json(ana)
  openApp('/login')

  submitForm('Log in', 'ana@example.com', 'correct horse')

  expect(await screen.findByRole('heading', { name: 'Skills' })).toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledWith('/api/auth/login', {
    method: 'POST',
    headers: { 'X-XSRF-TOKEN': 'test-token', 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: 'ana@example.com', password: 'correct horse' }),
  })
})

test('asks for a CSRF token first if the cookie is missing', async () => {
  document.cookie = 'XSRF-TOKEN=; max-age=0'
  routes['POST /api/auth/login'] = () => Response.json(ana)
  openApp('/login')
  await vi.waitFor(() => expect(fetchMock).toHaveBeenCalledTimes(1))
  routes['GET /api/me'] = () => {
    document.cookie = 'XSRF-TOKEN=fresh-token'
    return notLoggedIn()
  }

  submitForm('Log in', 'ana@example.com', 'correct horse')

  await screen.findByRole('heading', { name: 'Skills' })
  const loginCall = fetchMock.mock.calls.find(([url]) => url === '/api/auth/login')
  expect(loginCall?.[1]?.headers).toMatchObject({ 'X-XSRF-TOKEN': 'fresh-token' })
})

test('shows why a login failed and stays on the page', async () => {
  routes['POST /api/auth/login'] = () =>
    Response.json(
      { code: 'invalid_credentials', message: 'Email or password is incorrect.', fields: {} },
      { status: 401 },
    )
  openApp('/login')

  submitForm('Log in', 'ana@example.com', 'wrong')

  expect(await screen.findByRole('alert')).toHaveTextContent('Email or password is incorrect.')
  expect(screen.getByLabelText('Email')).toHaveValue('ana@example.com')
})

test('shows signup problems next to their fields', async () => {
  routes['POST /api/auth/signup'] = () =>
    Response.json(
      {
        code: 'validation_failed',
        message: 'Please fix the highlighted fields.',
        fields: { password: 'Use at least 8 characters.' },
      },
      { status: 400 },
    )
  openApp('/signup')

  submitForm('Sign up', 'ana@example.com', 'short')

  await screen.findByRole('alert')
  expect(screen.getByLabelText('Password')).toHaveAccessibleDescription('Use at least 8 characters.')
  expect(screen.getByLabelText('Password')).toBeInvalid()
  expect(screen.getByLabelText('Email')).toBeValid()
})

test('signing up opens the skills page', async () => {
  routes['POST /api/auth/signup'] = () => Response.json(ana, { status: 201 })
  openApp('/signup')

  submitForm('Sign up', 'ana@example.com', 'correct horse')

  expect(await screen.findByRole('heading', { name: 'Skills' })).toBeInTheDocument()
})

test('logging out returns to login and forgets the data', async () => {
  routes['GET /api/me'] = () => Response.json(ana)
  routes['POST /api/auth/logout'] = () => new Response(null, { status: 204 })
  routes['POST /api/auth/login'] = () => Response.json({ id: 2, email: 'ben@example.com' })
  openApp()
  await screen.findByText(/Java/)

  fireEvent.click(screen.getByRole('button', { name: 'Log out' }))
  await screen.findByRole('heading', { name: 'Log in' })
  submitForm('Log in', 'ben@example.com', 'correct horse')

  // Loading again shows that nothing was left over from the first user.
  expect(await screen.findByText('Loading skills…')).toBeInTheDocument()
  expect(await screen.findByText('ben@example.com')).toBeInTheDocument()
})

test('returns to login when the session has ended', async () => {
  routes['GET /api/me'] = () => Response.json(ana)
  routes['GET /api/skills'] = notLoggedIn

  openApp()

  expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument()
})

test('says so when the server is down', async () => {
  routes['POST /api/auth/login'] = () => new Response('Bad gateway', { status: 502 })
  openApp('/login')

  submitForm('Log in', 'ana@example.com', 'correct horse')

  expect(await screen.findByRole('alert')).toHaveTextContent('Something went wrong')
})
