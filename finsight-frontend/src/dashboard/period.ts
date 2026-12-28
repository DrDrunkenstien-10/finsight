import { endOfMonth, format, isValid, parseISO, startOfMonth, subMonths } from 'date-fns'
import { todayIso } from '@/lib/date'

export type PeriodKind = 'this-month' | 'last-month' | 'month' | 'this-year' | 'custom'

/** ISO dates, both inclusive. */
export interface DateRange {
  from: string
  to: string
}

export interface Period {
  kind: PeriodKind
  /** Null while a custom range is incomplete or reversed. */
  range: DateRange | null
}

/** Reads the period from the URL. Anything invalid means this month (DASH-2). */
export function readPeriod(params: URLSearchParams): Period {
  const today = parseISO(todayIso())
  const kind = params.get('period')
  if (kind === 'last-month') return { kind, range: monthOf(subMonths(today, 1)) }
  if (kind === 'this-year') return { kind, range: financialYearOf(today) }
  if (kind === 'month') {
    const month = params.get('month') ?? ''
    if (/^\d{4}-\d{2}$/.test(month) && isValid(parseISO(month))) {
      return { kind, range: monthOf(parseISO(month)) }
    }
  }
  if (kind === 'custom') return { kind, range: customRange(params.get('from'), params.get('to')) }
  return { kind: 'this-month', range: monthOf(today) }
}

/** The URL parameters for another kind of period, starting from the dates that are shown now. */
export function periodParams(kind: PeriodKind, shown: DateRange): Record<string, string> {
  if (kind === 'this-month') return {}
  if (kind === 'month') return { period: kind, month: shown.from.slice(0, 7) }
  if (kind === 'custom') return { period: kind, ...shown }
  return { period: kind }
}

function monthOf(date: Date): DateRange {
  return { from: toIso(startOfMonth(date)), to: toIso(endOfMonth(date)) }
}

/** From 1 April to 31 March (L10N-3). */
function financialYearOf(date: Date): DateRange {
  const startYear = date.getMonth() >= 3 ? date.getFullYear() : date.getFullYear() - 1
  return { from: `${startYear}-04-01`, to: `${startYear + 1}-03-31` }
}

function customRange(from: string | null, to: string | null): DateRange | null {
  return isDate(from) && isDate(to) && from <= to ? { from, to } : null
}

function isDate(text: string | null): text is string {
  return !!text && /^\d{4}-\d{2}-\d{2}$/.test(text) && isValid(parseISO(text))
}

function toIso(date: Date): string {
  return format(date, 'yyyy-MM-dd')
}
