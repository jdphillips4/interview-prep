import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import type { SubmitEvent } from 'react'
import { Navigate } from 'react-router'
import type { Credentials, User } from '../api/auth'
import { TextField } from '../components/TextField'
import { errorMessage, fieldErrors } from '../components/errors'
import { currentUserKey, useCurrentUser } from './currentUser'

interface AuthFormProps {
  title: string
  submitLabel: string
  passwordAutoComplete: 'current-password' | 'new-password'
  passwordHint?: string
  submit: (credentials: Credentials) => Promise<User>
}

/** The email and password form that the login and signup pages share. */
export function AuthForm({ title, submitLabel, passwordAutoComplete, passwordHint, submit }: AuthFormProps) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const { data: user } = useCurrentUser()
  const queryClient = useQueryClient()
  const mutation = useMutation({
    mutationFn: submit,
    // This makes useCurrentUser return the user, which triggers the redirect below.
    onSuccess: (loggedInUser) => queryClient.setQueryData(currentUserKey, loggedInUser),
  })
  const fields = fieldErrors(mutation.error)

  if (user) {
    return <Navigate to="/" replace />
  }

  function handleSubmit(event: SubmitEvent) {
    event.preventDefault() // Stops the browser from reloading the page.
    mutation.mutate({ email, password })
  }

  return (
    // noValidate: the server checks the input, so every message looks the same.
    <form onSubmit={handleSubmit} noValidate>
      <h2>{title}</h2>
      {mutation.isError && <p role="alert">{errorMessage(mutation.error)}</p>}
      <TextField
        id="email"
        label="Email"
        type="email"
        autoComplete="email"
        value={email}
        onChange={setEmail}
        error={fields.email}
      />
      <TextField
        id="password"
        label="Password"
        type="password"
        autoComplete={passwordAutoComplete}
        value={password}
        onChange={setPassword}
        error={fields.password}
        hint={passwordHint}
      />
      <button type="submit" disabled={mutation.isPending}>
        {submitLabel}
      </button>
    </form>
  )
}
