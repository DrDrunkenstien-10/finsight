import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, ApiError } from '@/api/client'
import type { components } from '@/api/schema'
import { type AuthStatus, authStatusKey, type CachedAuthStatus, markSignedOut } from './session'

type Schemas = components['schemas']

// Passwords are mutation variables, so drop finished mutations from memory at once.
const gcTime = 0

export function useAuthStatus() {
  return useQuery({
    queryKey: authStatusKey,
    queryFn: async ({ client }): Promise<CachedAuthStatus> => {
      const status = await api.get<AuthStatus>('/auth/status')
      const previous = client.getQueryData<CachedAuthStatus>(authStatusKey)
      // Only the client knows this, so keep it until the next sign-in.
      return { ...status, signedOutByUser: !status.username && previous?.signedOutByUser }
    },
  })
}

function useSaveStatus() {
  const client = useQueryClient()
  return async (status: AuthStatus) => {
    // A status request that started before signing in would overwrite this with "signed out".
    await client.cancelQueries({ queryKey: authStatusKey })
    client.setQueryData(authStatusKey, status)
  }
}

export function useLogIn() {
  const onSuccess = useSaveStatus()
  return useMutation({
    mutationFn: (body: Schemas['LoginRequest']) => api.post<AuthStatus>('/auth/login', body),
    onSuccess,
    gcTime,
  })
}

export function useSetUp() {
  const client = useQueryClient()
  const onSuccess = useSaveStatus()
  return useMutation({
    mutationFn: (body: Schemas['SetupRequest']) => api.post<AuthStatus>('/auth/setup', body),
    onSuccess,
    onError: (error) => {
      // Setup was completed elsewhere in the meantime.
      if (error instanceof ApiError && error.status === 409) {
        return client.invalidateQueries({ queryKey: authStatusKey })
      }
    },
    gcTime,
  })
}

export function useSignOut() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: () => api.post<void>('/auth/logout'),
    onSuccess: () => {
      markSignedOut(client, true)
      // Signing out removes the CSRF cookie; this request brings a new one for the next sign-in.
      return client.invalidateQueries({ queryKey: authStatusKey })
    },
  })
}

export function useChangePassword() {
  return useMutation({
    mutationFn: (body: Schemas['ChangePasswordRequest']) => api.put<void>('/auth/password', body),
    gcTime,
  })
}
