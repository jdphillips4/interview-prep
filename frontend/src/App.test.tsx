import { fireEvent, screen } from '@testing-library/react'
import { expect, test, vi } from 'vitest'
import { ana, job, notLoggedIn, openApp, server } from './test/fakeServer'

function submitForm(button: string, email: string, password: string) {
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: email } })
  fireEvent.change(screen.getByLabelText('Password'), { target: { value: password } })
  fireEvent.click(screen.getByRole('button', { name: button }))
}

test('shows the app name and the job list to a logged-in user', async () => {
  server.routes['GET /api/me'] = () => Response.json(ana)

  openApp()

  expect(screen.getByRole('heading', { name: 'Interview Prep' })).toBeInTheDocument()
  expect(await screen.findByRole('heading', { name: 'Jobs' })).toBeInTheDocument()
})

test('sends a logged-out visitor to login without loading private data', async () => {
  openApp()

  expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument()
  expect(server.fetch).not.toHaveBeenCalledWith('/api/jobs')
})

test('logging in sends the CSRF token and opens the job list', async () => {
  server.routes['POST /api/auth/login'] = () => Response.json(ana)
  openApp('/login')

  submitForm('Log in', 'ana@example.com', 'correct horse')

  expect(await screen.findByRole('heading', { name: 'Jobs' })).toBeInTheDocument()
  expect(server.fetch).toHaveBeenCalledWith('/api/auth/login', {
    method: 'POST',
    headers: { 'X-XSRF-TOKEN': 'test-token', 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: 'ana@example.com', password: 'correct horse' }),
  })
})

test('asks for a CSRF token first if the cookie is missing', async () => {
  document.cookie = 'XSRF-TOKEN=; max-age=0'
  server.routes['POST /api/auth/login'] = () => Response.json(ana)
  openApp('/login')
  await vi.waitFor(() => expect(server.fetch).toHaveBeenCalledTimes(1))
  server.routes['GET /api/me'] = () => {
    document.cookie = 'XSRF-TOKEN=fresh-token'
    return notLoggedIn()
  }

  submitForm('Log in', 'ana@example.com', 'correct horse')

  await screen.findByRole('heading', { name: 'Jobs' })
  const loginCall = server.fetch.mock.calls.find(([url]) => url === '/api/auth/login')
  expect(loginCall?.[1]?.headers).toMatchObject({ 'X-XSRF-TOKEN': 'fresh-token' })
})

test('shows why a login failed and stays on the page', async () => {
  server.routes['POST /api/auth/login'] = () =>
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
  server.routes['POST /api/auth/signup'] = () =>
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

test('signing up opens the job list', async () => {
  server.routes['POST /api/auth/signup'] = () => Response.json(ana, { status: 201 })
  openApp('/signup')

  submitForm('Sign up', 'ana@example.com', 'correct horse')

  expect(await screen.findByRole('heading', { name: 'Jobs' })).toBeInTheDocument()
})

test('logging out returns to login and forgets the data', async () => {
  server.routes['GET /api/me'] = () => Response.json(ana)
  server.routes['POST /api/auth/logout'] = () => new Response(null, { status: 204 })
  server.routes['POST /api/auth/login'] = () => Response.json({ id: 2, email: 'ben@example.com' })
  server.routes['GET /api/jobs'] = () => Response.json([job])
  openApp()
  await screen.findByText('Backend Engineer')

  fireEvent.click(screen.getByRole('button', { name: 'Log out' }))
  await screen.findByRole('heading', { name: 'Log in' })
  submitForm('Log in', 'ben@example.com', 'correct horse')

  // Loading again shows that nothing was left over from the first user.
  expect(await screen.findByText('Loading jobs…')).toBeInTheDocument()
  expect(screen.queryByText('Backend Engineer')).not.toBeInTheDocument()
})

test('returns to login when the session has ended', async () => {
  server.routes['GET /api/me'] = () => Response.json(ana)
  server.routes['GET /api/jobs'] = notLoggedIn

  openApp()

  expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument()
})

test('says so when the server is down', async () => {
  server.routes['POST /api/auth/login'] = () => new Response('Bad gateway', { status: 502 })
  openApp('/login')

  submitForm('Log in', 'ana@example.com', 'correct horse')

  expect(await screen.findByRole('alert')).toHaveTextContent('Something went wrong')
})
