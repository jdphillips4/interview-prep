import { MutationCache, QueryCache, QueryClient } from '@tanstack/react-query'
import { ApiError } from './api/client'
import { currentUserKey } from './auth/currentUser'

export function createQueryClient(): QueryClient {
  // If a session ends while the app is open, any request can find out first.
  // Marking the user as logged out here sends them to the login page.
  const onError = (error: Error) => {
    if (error instanceof ApiError && error.code === 'not_authenticated') {
      client.setQueryData(currentUserKey, null)
    }
  }

  const client = new QueryClient({
    queryCache: new QueryCache({ onError }),
    mutationCache: new MutationCache({ onError }),
    defaultOptions: {
      queries: {
        // Retry once, but not for 4xx errors, because asking again gives the same answer.
        retry: (failures, error) =>
          failures < 1 && !(error instanceof ApiError && error.status < 500),
      },
    },
  })
  return client
}
