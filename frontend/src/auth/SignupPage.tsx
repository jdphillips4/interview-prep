import { Link } from 'react-router'
import { signup } from '../api/auth'
import { AuthForm } from './AuthForm'

export function SignupPage() {
  return (
    <>
      <AuthForm
        title="Create an account"
        submitLabel="Sign up"
        passwordAutoComplete="new-password"
        passwordHint="At least 8 characters."
        submit={signup}
      />
      <p>
        Already have an account? <Link to="/login">Log in</Link>
      </p>
    </>
  )
}
