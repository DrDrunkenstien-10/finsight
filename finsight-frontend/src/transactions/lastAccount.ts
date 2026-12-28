// Only the ID: no financial data may be kept in browser storage (PWA-3).
const STORAGE_KEY = 'finsight-last-account'

/** The ID of the account that the last added transaction used, if any (TXN-9). */
export function getLastAccount(): string | null {
  return localStorage.getItem(STORAGE_KEY)
}

export function setLastAccount(id: number) {
  localStorage.setItem(STORAGE_KEY, String(id))
}
