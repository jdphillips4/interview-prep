import { screen } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { renderWithQueryClient } from '../test/renderWithQueryClient'
import { SkillsPage } from './SkillsPage'

function stubFetch(respond: () => Promise<Response>) {
  const fetchMock = vi.fn<typeof fetch>(respond)
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

afterEach(() => {
  vi.unstubAllGlobals()
})

test('shows a loading message while waiting', () => {
  stubFetch(() => new Promise(() => {})) // never finishes

  renderWithQueryClient(<SkillsPage />)

  expect(screen.getByRole('status')).toHaveTextContent('Loading skills')
})

test('lists the skills from the API', async () => {
  const fetchMock = stubFetch(async () =>
    Response.json([
      { id: 7, name: 'Docker', category: 'Tool' },
      { id: 1, name: 'Java', category: 'Language' },
    ]),
  )

  renderWithQueryClient(<SkillsPage />)

  const items = await screen.findAllByRole('listitem')
  expect(items.map((item) => item.textContent)).toEqual(['Docker (Tool)', 'Java (Language)'])
  expect(fetchMock).toHaveBeenCalledWith('/api/skills')
})

test('says so when there are no skills', async () => {
  stubFetch(async () => Response.json([]))

  renderWithQueryClient(<SkillsPage />)

  expect(await screen.findByText('No skills yet.')).toBeInTheDocument()
})

test('shows an error when the server fails', async () => {
  stubFetch(async () => new Response(null, { status: 500 }))

  renderWithQueryClient(<SkillsPage />)

  expect(await screen.findByRole('alert')).toHaveTextContent("couldn't load the skills")
})

test('shows an error when the network fails', async () => {
  stubFetch(async () => {
    throw new TypeError('Failed to fetch')
  })

  renderWithQueryClient(<SkillsPage />)

  expect(await screen.findByRole('alert')).toHaveTextContent("couldn't load the skills")
})
