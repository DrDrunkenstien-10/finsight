import { format, parseISO } from 'date-fns'

/** Today's date on this device, as `YYYY-MM-DD`. */
export function todayIso(): string {
  // Not toISOString, which is in UTC: in India that is yesterday until 05:30.
  return format(new Date(), 'yyyy-MM-dd')
}

/** Formats an ISO calendar date: `2026-12-26` becomes `26/12/2026`. */
export function formatDate(isoDate: string): string {
  // parseISO reads a date without a time as local midnight, so the day never shifts.
  return format(parseISO(isoDate), 'dd/MM/yyyy')
}
