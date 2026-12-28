import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { api, ApiError } from '@/api/client'
import type { components } from '@/api/schema'

type Schemas = components['schemas']
export type Category = Schemas['CategoryResponse']
export type CategoryKind = Category['kind']

const categoriesKey = ['categories']

export function useCategories() {
  return useQuery({
    queryKey: categoriesKey,
    queryFn: () => api.get<Category[]>('/categories'),
  })
}

/** Reloads the list after a change, and after a failure too, because the list may be out of date. */
function useRefresh() {
  const client = useQueryClient()
  return {
    // Not returned, so that a slow reload doesn't keep a dialog open.
    onSettled: () => void client.invalidateQueries({ queryKey: categoriesKey }),
    onError: (error: Error) => {
      // The reload removes the category's row, and its dialog with it.
      if (error instanceof ApiError && error.status === 404) toast.error(error.message)
    },
  }
}

export function useCreateCategory() {
  return useMutation({
    mutationFn: (body: Schemas['CreateCategoryRequest']) => api.post<Category>('/categories', body),
    ...useRefresh(),
  })
}

export function useRenameCategory(id: number) {
  return useMutation({
    mutationFn: (body: Schemas['RenameCategoryRequest']) =>
      api.put<Category>(`/categories/${id}`, body),
    ...useRefresh(),
  })
}

/** Takes the ID of the category that gets the transactions, if there are any (CAT-4). */
export function useDeleteCategory(id: number) {
  return useMutation({
    mutationFn: (moveTo?: string) =>
      api.delete<void>(`/categories/${id}${moveTo ? `?moveTo=${moveTo}` : ''}`),
    ...useRefresh(),
  })
}
