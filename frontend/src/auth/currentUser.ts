import { useQuery, useQueryClient } from '@tanstack/react-query'
import { fetchCurrentUser } from '../api/auth'

export const currentUserKey = ['me']

/** Who is logged in: undefined while loading, null when logged out. */
export function useCurrentUser() {
  return useQuery({ queryKey: currentUserKey, queryFn: fetchCurrentUser, staleTime: Infinity })
}

/** Call after logging out or deleting the account. The private pages then redirect to login. */
export function useForgetUser() {
  const queryClient = useQueryClient()

  return () => {
    queryClient.setQueryData(currentUserKey, null)
    // Drop everything else, so the next person to log in never sees this user's data.
    queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== currentUserKey[0] })
  }
}
