import { MutationCache, QueryCache, QueryClient } from '@tanstack/react-query'
import { markSignedOut } from '@/auth/session'
import { ApiError } from './client'

export function createQueryClient(): QueryClient {
  // Any 401 means that the session has ended (AUTH-11).
  const onError = (error: Error) => {
    if (error instanceof ApiError && error.status === 401) markSignedOut(client)
  }

  // In memory only: financial data must never be persisted in browser storage.
  const client = new QueryClient({
    queryCache: new QueryCache({ onError }),
    mutationCache: new MutationCache({ onError }),
    defaultOptions: {
      queries: {
        // Repeating a request the server rejected (4xx) can't succeed.
        retry: (failureCount, error) =>
          failureCount < 3 && !(error instanceof ApiError && error.status < 500),
      },
    },
  })
  return client
}

export const queryClient = createQueryClient()
