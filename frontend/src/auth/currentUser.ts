import { useQuery } from '@tanstack/react-query'
import { fetchCurrentUser } from '../api/auth'

export const currentUserKey = ['me']

/** Who is logged in: undefined while loading, null when logged out. */
export function useCurrentUser() {
  return useQuery({ queryKey: currentUserKey, queryFn: fetchCurrentUser, staleTime: Infinity })
}
