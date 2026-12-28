import type { QueryClient } from '@tanstack/react-query'
import type { components } from '@/api/schema'

export type AuthStatus = components['schemas']['AuthStatus']

/** The status as cached, which also remembers why the user is signed out. */
export type CachedAuthStatus = AuthStatus & { signedOutByUser?: boolean }

export const authStatusKey = ['auth', 'status']

/** Forgets the user and everything fetched for them. `AuthGate` then shows the sign-in page. */
export function markSignedOut(client: QueryClient, signedOutByUser = false) {
  client.setQueryData<CachedAuthStatus>(authStatusKey, {
    setupRequired: false,
    username: null,
    signedOutByUser,
  })
  client.removeQueries({ predicate: (query) => query.queryKey[0] !== authStatusKey[0] })
}
