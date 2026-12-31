import type { Backup } from './backupQueries'

/** Reads a backup far enough to describe it. Throws if it isn't one; the server checks the rest. */
export async function readBackup(file: File): Promise<Backup> {
  const backup = JSON.parse(await file.text()) as Partial<Backup> | null
  const known =
    typeof backup?.formatVersion === 'number' &&
    !Number.isNaN(Date.parse(backup.createdAt ?? '')) &&
    [backup.accounts, backup.categories, backup.transactions].every(Array.isArray)
  if (!known) throw new Error('Not a backup')
  return backup as Backup
}
