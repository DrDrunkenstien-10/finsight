import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '@/api/client'
import type { components } from '@/api/schema'
import { authStatusKey } from '@/auth/session'
import { todayIso } from '@/lib/date'

export type Backup = components['schemas']['Backup']

/** Fetched rather than linked to, so that errors and an ended session are handled as usual. */
export function useDownloadBackup() {
  return useMutation({
    mutationFn: () => api.get<Backup>('/backup'),
    onSuccess: (backup) => saveFile(backup, `finsight-backup-${todayIso()}.json`),
  })
}

export function useRestoreBackup() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: (backup: Backup) => api.post<void>('/backup/restore', backup),
    // After a failure too: the data may have been replaced even if the answer got lost. Removed
    // rather than reloaded, because an ID can now belong to something else.
    onSettled: () =>
      client.removeQueries({ predicate: (query) => query.queryKey[0] !== authStatusKey[0] }),
  })
}

function saveFile(content: unknown, name: string) {
  const url = URL.createObjectURL(new Blob([JSON.stringify(content)], { type: 'application/json' }))
  const link = document.createElement('a')
  link.href = url
  link.download = name
  link.click()
  // Not at once, because some browsers start the download later.
  setTimeout(() => URL.revokeObjectURL(url), 60_000)
}
