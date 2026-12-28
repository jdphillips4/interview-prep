import { fireEvent, screen } from '@testing-library/react'
import { expect, test } from 'vitest'
import { ana, errorResponse, openApp, server } from '../test/fakeServer'

async function confirmDeletion() {
  fireEvent.click(await screen.findByRole('button', { name: 'Delete account' }))
  fireEvent.click(screen.getByRole('button', { name: 'Yes, delete my account' }))
}

test('deletes the account and returns to login', async () => {
  server.routes['GET /api/me'] = () => Response.json(ana)
  server.routes['DELETE /api/me'] = () => new Response(null, { status: 204 })
  openApp('/account')
  expect(await screen.findByText('Logged in as ana@example.com.')).toBeInTheDocument()

  await confirmDeletion()

  expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument()
})

test('stays logged in when deletion fails', async () => {
  server.routes['GET /api/me'] = () => Response.json(ana)
  server.routes['DELETE /api/me'] = () =>
    errorResponse(500, 'internal_error', 'Something went wrong. Please try again.')
  openApp('/account')

  await confirmDeletion()

  expect(await screen.findByRole('alert')).toHaveTextContent('Something went wrong')
  expect(screen.getByRole('heading', { name: 'Account' })).toBeInTheDocument()
})
