import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { api, ApiError } from '@/api/client'
import type { components } from '@/api/schema'

type Schemas = components['schemas']
export type Account = Schemas['AccountResponse']
export type AccountDetails = Schemas['AccountRequest']
export type AccountType = Account['type']

const accountsKey = ['accounts']

export function useAccounts() {
  return useQuery({
    queryKey: accountsKey,
    queryFn: () => api.get<Account[]>('/accounts'),
  })
}

/**
 * Reloads the list after a change, and after a failure too, because the list may be out of date.
 * `closedBy` lists the errors after which the reload removes the dialog that would show them.
 */
function useRefresh(closedBy = [404]) {
  const client = useQueryClient()
  return {
    // Not returned, so that a slow reload doesn't keep a dialog open.
    onSettled: () => void client.invalidateQueries({ queryKey: accountsKey }),
    onError: (error: Error) => {
      if (error instanceof ApiError && closedBy.includes(error.status)) toast.error(error.message)
    },
  }
}

export function useCreateAccount() {
  return useMutation({
    mutationFn: (body: AccountDetails) => api.post<Account>('/accounts', body),
    ...useRefresh(),
  })
}

export function useUpdateAccount(id: number) {
  return useMutation({
    mutationFn: (body: AccountDetails) => api.put<Account>(`/accounts/${id}`, body),
    ...useRefresh(),
  })
}

/** Archives or restores an account. The caller reports errors. */
export function useSetArchived(id: number) {
  return useMutation({
    mutationFn: (archived: boolean) =>
      api.post<Account>(`/accounts/${id}/${archived ? 'archive' : 'restore'}`),
    ...useRefresh([]),
  })
}

export function useDeleteAccount(id: number) {
  return useMutation({
    mutationFn: () => api.delete<void>(`/accounts/${id}`),
    // After a 409 the account has transactions, so Archive takes the place of Delete.
    ...useRefresh([404, 409]),
  })
}
