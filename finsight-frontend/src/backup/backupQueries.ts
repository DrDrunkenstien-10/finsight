import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '@/api/client'
import type { components } from '@/api/schema'
import { authStatusKey } from '@/auth/session'
import { todayIso } from '@/lib/date'
import { saveFile } from '@/lib/saveFile'

export type Backup = components['schemas']['Backup']

/** Fetched rather than linked to, so that errors and an ended session are handled as usual. */
export function useDownloadBackup() {
  return useMutation({
    mutationFn: () => api.get<Backup>('/backup'),
    onSuccess: (backup) =>
      saveFile(
        new Blob([JSON.stringify(backup)], { type: 'application/json' }),
        `finsight-backup-${todayIso()}.json`,
      ),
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
