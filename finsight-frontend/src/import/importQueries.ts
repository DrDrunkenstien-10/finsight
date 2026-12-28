import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '@/api/client'
import type { components } from '@/api/schema'

type Schemas = components['schemas']
export type Preview = Schemas['GpayPreview']
export type PreviewRow = Schemas['Row']
export type ImportRequest = Schemas['GpayImportRequest']

/** Reads a statement on the server, which saves nothing yet. */
export function usePreviewStatement() {
  return useMutation({
    mutationFn: (file: File) => {
      const body = new FormData()
      body.append('file', file)
      return api.post<Preview>('/imports/gpay/preview', body)
    },
  })
}

export function useImportStatement() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: (body: ImportRequest) =>
      api.post<Schemas['GpayImportResult']>('/imports/gpay', body),
    // After a failure too, because an account or category may have changed.
    onSettled: () => {
      for (const key of ['transactions', 'accounts', 'categories']) {
        void client.invalidateQueries({ queryKey: [key] })
      }
    },
  })
}
