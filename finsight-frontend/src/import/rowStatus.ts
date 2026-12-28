import type { PreviewRow } from './importQueries'

/** The account ID chosen for each bank account, by its name in the statement. Empty if none is chosen. */
export type Matches = Record<string, string>

/** Why a row can't be imported, or undefined if it can. */
export function blockedReason(row: PreviewRow, matches: Matches): string | undefined {
  if (row.alreadyImported) return 'Already imported'
  if (!matches[row.bankAccount]) return `Choose an account for ${row.bankAccount}`
  if (row.type !== 'TRANSFER') return undefined
  if (!row.toBankAccount)
    return "The statement doesn't name the other account. Add this one by hand."
  if (!matches[row.toBankAccount]) return `Choose an account for ${row.toBankAccount}`
  if (matches[row.toBankAccount] === matches[row.bankAccount]) {
    return 'Both bank accounts are matched to the same account'
  }
  return undefined
}

/** Whether the chosen account already has a transaction like this one, entered by hand (GPAY-8). */
export function isPossibleDuplicate(row: PreviewRow, matches: Matches): boolean {
  return row.possibleDuplicateAccountIds.some((id) => String(id) === matches[row.bankAccount])
}
