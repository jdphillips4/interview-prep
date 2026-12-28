import { useMutation } from '@tanstack/react-query'
import { NavLink, Navigate, Outlet } from 'react-router'
import { logout } from '../api/auth'
import { useCurrentUser, useForgetUser } from './currentUser'

/** Wraps the private pages: shows them to logged-in users and sends everyone else to login. */
export function RequireLogin() {
  const { data: user, isError } = useCurrentUser()
  const forgetUser = useForgetUser()
  const logoutMutation = useMutation({ mutationFn: logout, onSuccess: forgetUser })

  if (user === undefined) {
    return isError ? (
      <p role="alert">We couldn't reach the server. Refresh the page to try again.</p>
    ) : (
      <p role="status">Loading…</p>
    )
  }

  if (user === null) {
    return <Navigate to="/login" replace />
  }

  return (
    <>
      <nav>
        <NavLink to="/">Jobs</NavLink>
        <NavLink to="/review">Review</NavLink>
        <NavLink to="/resume">Resume</NavLink>
        <NavLink to="/skills">Skills</NavLink>
        <NavLink to="/account">Account</NavLink>
        <button type="button" onClick={() => logoutMutation.mutate()} disabled={logoutMutation.isPending}>
          Log out
        </button>
      </nav>
      {logoutMutation.isError && <p role="alert">We couldn't log you out. Please try again.</p>}
      <Outlet />
    </>
  )
}
