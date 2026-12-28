import { fireEvent, screen } from '@testing-library/react'
import { beforeEach, expect, test } from 'vitest'
import { ana, errorResponse, notFound, openApp, server } from '../test/fakeServer'

const updatedAt = '2026-01-15T12:00:00Z'

beforeEach(() => {
  server.routes['GET /api/me'] = () => Response.json(ana)
  server.routes['GET /api/resume'] = notFound
})

async function typeResume(value: string) {
  fireEvent.change(await screen.findByLabelText('Resume text'), { target: { value } })
}

test('starts empty, then saves', async () => {
  server.routes['PUT /api/resume'] = () => Response.json({ content: 'Java', updatedAt })
  openApp('/resume')
  expect(await screen.findByLabelText('Resume text')).toHaveValue('')
  expect(screen.queryByRole('button', { name: 'Delete resume' })).not.toBeInTheDocument()

  await typeResume('  Java  ')
  fireEvent.click(screen.getByRole('button', { name: 'Save resume' }))

  expect(await screen.findByText('Resume saved.')).toBeInTheDocument()
  // The box shows the server's cleaned-up version.
  expect(screen.getByLabelText('Resume text')).toHaveValue('Java')
})

test('keeps unsaved text when saving fails', async () => {
  server.routes['GET /api/resume'] = () => Response.json({ content: 'Old', updatedAt })
  server.routes['PUT /api/resume'] = () =>
    errorResponse(400, 'validation_failed', 'Please fix the highlighted fields.', {
      content: 'Use 20,000 characters or fewer.',
    })
  openApp('/resume')

  await typeResume('New')
  fireEvent.click(screen.getByRole('button', { name: 'Save resume' }))

  await screen.findByRole('alert')
  expect(screen.getByLabelText('Resume text')).toHaveValue('New')
  expect(screen.getByLabelText('Resume text')).toHaveAccessibleDescription('Use 20,000 characters or fewer.')
})

test('keeps text typed while a save is running', async () => {
  let finishSave: (response: Response) => void = () => {}
  server.routes['PUT /api/resume'] = () => new Promise((resolve) => (finishSave = resolve))
  openApp('/resume')

  await typeResume('Java')
  fireEvent.click(screen.getByRole('button', { name: 'Save resume' }))
  await screen.findByRole('button', { name: 'Saving…' })
  await typeResume('Java and SQL')
  finishSave(Response.json({ content: 'Java', updatedAt }))

  await screen.findByRole('button', { name: 'Save resume' })
  expect(screen.getByLabelText('Resume text')).toHaveValue('Java and SQL')
  expect(screen.queryByText('Resume saved.')).not.toBeInTheDocument()
})

test('deletes the resume after asking', async () => {
  server.routes['GET /api/resume'] = () => Response.json({ content: 'Java', updatedAt })
  server.routes['DELETE /api/resume'] = () => new Response(null, { status: 204 })
  openApp('/resume')

  fireEvent.click(await screen.findByRole('button', { name: 'Delete resume' }))
  fireEvent.click(screen.getByRole('button', { name: 'Yes, delete it' }))

  await expect.poll(() => screen.getByLabelText('Resume text')).toHaveValue('')
  expect(screen.queryByRole('button', { name: 'Delete resume' })).not.toBeInTheDocument()
})
