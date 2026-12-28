import { fireEvent, screen } from '@testing-library/react'
import { beforeEach, expect, test } from 'vitest'
import { ana, errorResponse, openApp, server } from '../test/fakeServer'

beforeEach(async () => {
  server.routes['GET /api/me'] = () => Response.json(ana)
  openApp('/cards/new')
  await screen.findByRole('heading', { name: 'Write a card' })
})

function submit() {
  for (const [label, value] of [
    ['Skill', 'Java'],
    ['Question', 'What is a class?'],
    ['Answer', 'A blueprint.'],
  ] as const) {
    fireEvent.change(screen.getByLabelText(label), { target: { value } })
  }
  fireEvent.click(screen.getByRole('button', { name: 'Save card' }))
}

test('saves a card and clears the form for the next one', async () => {
  server.routes['POST /api/cards'] = () => Response.json({ id: 1 }, { status: 201 })

  submit()

  expect(await screen.findByText('Card saved.')).toBeInTheDocument()
  expect(screen.getByLabelText('Skill')).toHaveValue('Java')
  expect(screen.getByLabelText('Question')).toHaveValue('')
})

test('keeps what was typed when saving fails', async () => {
  server.routes['POST /api/cards'] = () =>
    errorResponse(409, 'duplicate_card', 'You already have a card with this question.')

  submit()

  expect(await screen.findByRole('alert')).toHaveTextContent('already have a card')
  expect(screen.getByLabelText('Question')).toHaveValue('What is a class?')
})
