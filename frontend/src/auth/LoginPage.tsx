import { Link } from 'react-router'
import { login } from '../api/auth'
import { AuthForm } from './AuthForm'

export function LoginPage() {
  return (
    <>
      <AuthForm title="Log in" submitLabel="Log in" passwordAutoComplete="current-password" submit={login} />
      <p>
        New here? <Link to="/signup">Create an account</Link>
      </p>
    </>
  )
}
