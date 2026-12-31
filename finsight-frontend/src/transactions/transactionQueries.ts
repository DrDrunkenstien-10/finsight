import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '@/api/client'
import type { components } from '@/api/schema'
import { todayIso } from '@/lib/date'
import { saveFile } from '@/lib/saveFile'

type Schemas = components['schemas']
export type Transaction = Schemas['TransactionResponse']
export type TransactionDetails = Schemas['TransactionRequest']
export type TransactionType = Transaction['type']

const listKey = ['transactions', 'list']

/** One page of the list. `query` holds the backend's parameters, and may be empty. */
export function useTransactions(query: string) {
  return useQuery({
    queryKey: [...listKey, query],
    queryFn: () => api.get<Schemas['TransactionPage']>(`/transactions${query ? `?${query}` : ''}`),
    // Keeps the list in place while the next page or filter loads.
    placeholderData: keepPreviousData,
  })
}

/** Saves every match as a CSV file (DATA-3). `query` holds the filters, and may be empty. */
export function useExportTransactions() {
  return useMutation({
    mutationFn: (query: string) =>
      api.download(`/transactions/export${query ? `?${query}` : ''}`, 'text/csv'),
    onSuccess: (file) => saveFile(file, `finsight-transactions-${todayIso()}.csv`),
  })
}

export function useTransaction(id: string) {
  return useQuery({
    queryKey: ['transactions', 'one', id],
    queryFn: () => api.get<Transaction>(`/transactions/${id}`),
    // Not cached, so that the edit form never starts with outdated details.
    gcTime: 0,
  })
}

function useRefreshList() {
  const client = useQueryClient()
  // Not returned, so that a slow reload doesn't delay leaving the form.
  return { onSettled: () => void client.invalidateQueries({ queryKey: listKey }) }
}

export function useCreateTransaction() {
  return useMutation({
    mutationFn: (body: TransactionDetails) => api.post<Transaction>('/transactions', body),
    ...useRefreshList(),
  })
}

export function useUpdateTransaction(id: number) {
  return useMutation({
    mutationFn: (body: TransactionDetails) => api.put<Transaction>(`/transactions/${id}`, body),
    ...useRefreshList(),
  })
}

export function useDeleteTransaction(id: number) {
  return useMutation({
    mutationFn: () => api.delete<void>(`/transactions/${id}`),
    ...useRefreshList(),
  })
}
