import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Navigate, Outlet } from 'react-router'
import { logout } from '../api/auth'
import { currentUserKey, useCurrentUser } from './currentUser'

/** Wraps the private pages: shows them to logged-in users and sends everyone else to login. */
export function RequireLogin() {
  const { data: user, isPending, isError } = useCurrentUser()
  const queryClient = useQueryClient()
  const logoutMutation = useMutation({
    mutationFn: logout,
    onSuccess: () => {
      queryClient.setQueryData(currentUserKey, null)
      // Drop everything else, so the next person to log in never sees this user's data.
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== currentUserKey[0] })
    },
  })

  if (isPending) {
    return <p role="status">Loading…</p>
  }

  if (isError) {
    return <p role="alert">We couldn't reach the server. Refresh the page to try again.</p>
  }

  if (user === null) {
    return <Navigate to="/login" replace />
  }

  return (
    <>
      <div className="account">
        <span>{user.email}</span>
        <button type="button" onClick={() => logoutMutation.mutate()} disabled={logoutMutation.isPending}>
          Log out
        </button>
      </div>
      {logoutMutation.isError && <p role="alert">We couldn't log you out. Please try again.</p>}
      <Outlet />
    </>
  )
}
