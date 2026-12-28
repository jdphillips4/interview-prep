import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import type { SubmitEvent } from 'react'
import { Navigate } from 'react-router'
import type { Credentials, User } from '../api/auth'
import { ApiError } from '../api/client'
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

  if (user) {
    return <Navigate to="/" replace />
  }

  function handleSubmit(event: SubmitEvent) {
    event.preventDefault() // Stops the browser from reloading the page.
    mutation.mutate({ email, password })
  }

  const fields = mutation.error instanceof ApiError ? mutation.error.fields : {}
  const message =
    mutation.error instanceof ApiError
      ? mutation.error.message
      : "We couldn't reach the server. Please try again."

  return (
    // noValidate: the server checks the input, so every message looks the same.
    <form onSubmit={handleSubmit} noValidate>
      <h2>{title}</h2>
      {mutation.isError && <p role="alert">{message}</p>}

      <label htmlFor="email">Email</label>
      <input
        id="email"
        type="email"
        autoComplete="email"
        value={email}
        onChange={(event) => setEmail(event.target.value)}
        aria-invalid={fields.email !== undefined}
        aria-describedby={fields.email ? 'email-error' : undefined}
      />
      {fields.email && (
        <p id="email-error" className="field-error">
          {fields.email}
        </p>
      )}

      <label htmlFor="password">Password</label>
      <input
        id="password"
        type="password"
        autoComplete={passwordAutoComplete}
        value={password}
        onChange={(event) => setPassword(event.target.value)}
        aria-invalid={fields.password !== undefined}
        aria-describedby={fields.password ? 'password-error' : passwordHint ? 'password-hint' : undefined}
      />
      {fields.password ? (
        <p id="password-error" className="field-error">
          {fields.password}
        </p>
      ) : (
        passwordHint && <p id="password-hint">{passwordHint}</p>
      )}

      <button type="submit" disabled={mutation.isPending}>
        {submitLabel}
      </button>
    </form>
  )
}
