import { act, fireEvent, screen, within } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { ana, errorResponse, job, notFound, openApp, server } from '../test/fakeServer'

beforeEach(() => {
  server.routes['GET /api/me'] = () => Response.json(ana)
})

afterEach(() => {
  vi.useRealTimers()
})

const fill = (label: string, value: string) =>
  fireEvent.change(screen.getByLabelText(label), { target: { value } })
const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }))

test('says so when there are no jobs', async () => {
  openApp()

  expect(await screen.findByText(/No jobs yet/)).toBeInTheDocument()
})

test('shows an error when the list fails to load', async () => {
  server.routes['GET /api/jobs'] = () => errorResponse(400, 'bad_request', 'Nope')

  openApp()

  expect(await screen.findByRole('alert')).toHaveTextContent("couldn't load your jobs")
})

test('opens a job from the list', async () => {
  server.routes['GET /api/jobs'] = () => Response.json([job])
  server.routes['GET /api/jobs/7'] = () => Response.json(job)
  openApp()

  fireEvent.click(await screen.findByRole('link', { name: 'Backend Engineer' }))

  expect(await screen.findByText('Java and SQL')).toBeInTheDocument()
})

test('adds a job and opens it', async () => {
  server.routes['POST /api/jobs'] = () => Response.json(job, { status: 201 })
  server.routes['GET /api/jobs/7'] = () => Response.json(job)
  openApp('/jobs/new')
  await screen.findByRole('heading', { name: 'Add a job' })

  fill('Job title', 'Backend Engineer')
  fill('Company', 'Acme')
  fill('Job description', 'Java and SQL')
  click('Save job')

  expect(await screen.findByRole('heading', { name: 'Backend Engineer' })).toBeInTheDocument()
  const post = server.fetch.mock.calls.find(([, init]) => init?.method === 'POST')
  expect(post?.[1]?.body).toBe(
    JSON.stringify({ title: 'Backend Engineer', company: 'Acme', description: 'Java and SQL' }),
  )
})

test('shows problems next to their fields and keeps what was typed', async () => {
  server.routes['POST /api/jobs'] = () =>
    errorResponse(400, 'validation_failed', 'Please fix the highlighted fields.', {
      company: 'Enter the company.',
    })
  openApp('/jobs/new')
  await screen.findByRole('heading', { name: 'Add a job' })

  fill('Job title', 'Backend Engineer')
  click('Save job')

  await screen.findByRole('alert')
  expect(screen.getByLabelText('Company')).toHaveAccessibleDescription('Enter the company.')
  expect(screen.getByLabelText('Job title')).toHaveValue('Backend Engineer')
})

test('asks before deleting a job', async () => {
  let deleted = false
  server.routes['GET /api/jobs/7'] = () => Response.json(job)
  server.routes['DELETE /api/jobs/7'] = () => {
    deleted = true
    return new Response(null, { status: 204 })
  }
  openApp('/jobs/7')
  await screen.findByRole('heading', { name: 'Backend Engineer' })

  click('Delete job')
  click('Cancel')
  expect(deleted).toBe(false)

  click('Delete job')
  click('Yes, delete it')
  expect(await screen.findByText(/No jobs yet/)).toBeInTheDocument()
  expect(deleted).toBe(true)
})

test("says so when a job doesn't exist", async () => {
  server.routes['GET /api/jobs/99'] = notFound

  openApp('/jobs/99')

  expect(await screen.findByText(/couldn't find that job/)).toBeInTheDocument()
})

test('shows progress, then the skills when they are ready', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  let requests = 0
  server.routes['GET /api/jobs/7'] = () => {
    requests++
    return Response.json(
      requests < 3
        ? { ...job, status: 'PROCESSING' }
        : {
            ...job,
            skills: [
              { id: 1, name: 'Java', category: 'Language', importance: 'REQUIRED', evidence: 'Must know Java' },
              { id: 2, name: 'Docker', category: 'Tool', importance: 'NICE_TO_HAVE', evidence: 'Docker a plus' },
            ],
          },
    )
  }
  openApp('/jobs/7')
  expect(await screen.findByText(/Finding the skills/)).toBeInTheDocument()

  await act(() => vi.advanceTimersByTimeAsync(4100))

  const required = within(screen.getByRole('list', { name: 'Required' }))
  expect(required.getByText('Java')).toBeInTheDocument()
  expect(required.getByText(/Must know Java/)).toBeInTheDocument()
  expect(within(screen.getByRole('list', { name: 'Nice to have' })).getByText('Docker')).toBeInTheDocument()

  // Finished, so it stops asking.
  await act(() => vi.advanceTimersByTimeAsync(10_000))
  expect(requests).toBe(3)
})

test('says so when no skills were found', async () => {
  server.routes['GET /api/jobs/7'] = () => Response.json(job)

  openApp('/jobs/7')

  expect(await screen.findByText(/didn't find any technical skills/)).toBeInTheDocument()
})

test('retries a failed job', async () => {
  server.routes['GET /api/jobs/7'] = () => Response.json({ ...job, status: 'FAILED' })
  server.routes['POST /api/jobs/7/retry'] = () => Response.json({ ...job, status: 'PROCESSING' })
  openApp('/jobs/7')
  expect(await screen.findByText(/couldn't find the skills/)).toBeInTheDocument()

  click('Try again')

  expect(await screen.findByText(/Finding the skills/)).toBeInTheDocument()
})

test('shows the status of each job in the list', async () => {
  server.routes['GET /api/jobs'] = () => Response.json([{ ...job, status: 'FAILED' }])

  openApp()

  expect(await screen.findByText(/Needs a retry/)).toBeInTheDocument()
})
