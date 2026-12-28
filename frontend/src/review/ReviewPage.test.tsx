import { act, fireEvent, screen } from '@testing-library/react'
import { beforeEach, expect, test } from 'vitest'
import type { Review } from '../api/reviews'
import { ana, errorResponse, openApp, server } from '../test/fakeServer'

const cards = [
  { cardId: 1, skill: 'Java', question: 'What is a class?', answer: 'A blueprint.' },
  { cardId: 2, skill: 'SQL', question: 'What is a join?', answer: 'It combines tables.' },
  { cardId: 3, skill: 'SQL', question: 'What is an index?', answer: 'A lookup structure.' },
]

/** What the fake server was sent, in order. */
let sent: Review[]

beforeEach(() => {
  sent = []
  server.routes['GET /api/me'] = () => Response.json(ana)
  server.routes['GET /api/reviews/due'] = () => Response.json(cards)
  server.routes['POST /api/reviews'] = (init) => {
    sent.push(JSON.parse(String(init?.body)) as Review)
    return new Response(null, { status: 204 })
  }
})

const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }))

test('hides the answer until asked, then moves on after a rating', async () => {
  openApp('/review')
  expect(await screen.findByText('What is a class?')).toHaveFocus()
  expect(screen.queryByText('A blueprint.')).not.toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Good' })).not.toBeInTheDocument()

  click('Show answer')
  expect(screen.getByText('A blueprint.')).toHaveFocus()
  click('Good')

  expect(await screen.findByText('What is a join?')).toHaveFocus()
  expect(screen.queryByText('It combines tables.')).not.toBeInTheDocument()
  expect(screen.getByText('Card 2 of 3')).toBeInTheDocument()
  expect(sent).toEqual([{ id: expect.any(String) as string, cardId: 1, rating: 'GOOD' }])
})

test('a double click sends one review id and skips no cards', async () => {
  openApp('/review')
  await screen.findByText('What is a class?')
  click('Show answer')

  const good = screen.getByRole('button', { name: 'Good' })
  act(() => {
    // Both clicks land before React can disable the button.
    good.click()
    good.click()
  })

  expect(await screen.findByText('What is a join?')).toBeInTheDocument()
  await expect.poll(() => sent.length).toBe(2)
  expect(sent[0]?.id).toBe(sent[1]?.id)
  expect(screen.getByText('Card 2 of 3')).toBeInTheDocument()
})

test('uses a new review id for each card', async () => {
  openApp('/review')
  await screen.findByText('What is a class?')
  click('Show answer')
  click('Good')
  await screen.findByText('What is a join?')
  click('Show answer')
  click('Again')
  await screen.findByText('What is an index?')

  expect(sent[0]?.id).not.toBe(sent[1]?.id)
  expect(sent[1]?.rating).toBe('AGAIN')
})

test('stays on the card when saving fails, and tries again with the same id', async () => {
  const save = server.routes['POST /api/reviews']!
  server.routes['POST /api/reviews'] = (init) => {
    void save(init)
    return errorResponse(500, 'internal_error', 'Something went wrong.')
  }
  openApp('/review')
  await screen.findByText('What is a class?')
  click('Show answer')
  click('Hard')

  expect(await screen.findByRole('alert')).toHaveTextContent('Choose your rating again')
  expect(screen.getByText('A blueprint.')).toBeInTheDocument()

  server.routes['POST /api/reviews'] = save
  click('Hard')
  expect(await screen.findByText('What is a join?')).toBeInTheDocument()
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  expect(sent[0]?.id).toBe(sent[1]?.id)
})

test('finishes the session and can start another', async () => {
  server.routes['GET /api/reviews/due'] = () => Response.json(cards.slice(0, 1))
  openApp('/review')
  await screen.findByText('What is a class?')
  click('Show answer')
  click('Easy')

  expect(await screen.findByText('Done! You reviewed 1 card.')).toBeInTheDocument()

  server.routes['GET /api/reviews/due'] = () => Response.json(cards.slice(1))
  click('Keep going')
  expect(await screen.findByText('What is a join?')).toBeInTheDocument()
  expect(screen.getByText('Card 1 of 2')).toBeInTheDocument()
})

test('starts fresh when the next session begins with the same card', async () => {
  server.routes['GET /api/reviews/due'] = () => Response.json(cards.slice(0, 1))
  openApp('/review')
  await screen.findByText('What is a class?')
  click('Show answer')
  click('Again')
  await screen.findByText(/Done!/)

  click('Keep going')

  await screen.findByText('What is a class?')
  expect(screen.queryByText('A blueprint.')).not.toBeInTheDocument()
  click('Show answer')
  click('Good')
  await screen.findByText(/Done!/)
  expect(sent[0]?.id).not.toBe(sent[1]?.id)
})

test("can review one job's cards", async () => {
  server.routes['GET /api/reviews/due?jobId=7'] = () => Response.json(cards.slice(1, 2))

  openApp('/review?jobId=7')

  expect(await screen.findByText('What is a join?')).toBeInTheDocument()
})

test('says so when there are no cards', async () => {
  server.routes['GET /api/reviews/due'] = () => Response.json([])

  openApp('/review')

  expect(await screen.findByText(/No cards yet/)).toBeInTheDocument()
})

test('shows an error when cards fail to load', async () => {
  server.routes['GET /api/reviews/due'] = () => errorResponse(400, 'bad_request', 'Nope')

  openApp('/review')

  expect(await screen.findByRole('alert')).toHaveTextContent("couldn't load your cards")
})
