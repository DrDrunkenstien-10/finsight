import { QueryClient } from '@tanstack/react-query'
import { ApiError } from './client'

// In memory only: financial data must never be persisted in browser storage.
export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // Repeating a request the server rejected (4xx) can't succeed.
      retry: (failureCount, error) =>
        failureCount < 3 && !(error instanceof ApiError && error.status < 500),
    },
  },
})
