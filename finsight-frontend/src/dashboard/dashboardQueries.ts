import { keepPreviousData, skipToken, useQuery } from '@tanstack/react-query'
import { api } from '@/api/client'
import type { components } from '@/api/schema'
import type { DateRange } from './period'

type Schemas = components['schemas']
export type MonthlyTotals = Schemas['MonthlyTotals']
/** With the dates it is about, because the previous period stays visible while the next one loads. */
export type Summary = Schemas['DashboardSummary'] & { range: DateRange }

/** Doesn't load anything while the range is null. */
export function useSummary(range: DateRange | null) {
  return useQuery({
    queryKey: ['dashboard', 'summary', range],
    queryFn: range
      ? async (): Promise<Summary> => ({
          ...(await api.get<Schemas['DashboardSummary']>(
            `/dashboard/summary?from=${range.from}&to=${range.to}`,
          )),
          range,
        })
      : skipToken,
    placeholderData: keepPreviousData,
  })
}

export function useMonthlyTotals() {
  return useQuery({
    queryKey: ['dashboard', 'monthly-totals'],
    queryFn: () => api.get<MonthlyTotals[]>('/dashboard/monthly-totals'),
  })
}
