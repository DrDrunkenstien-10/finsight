import { format, parseISO } from 'date-fns'
import { lazy, Suspense } from 'react'
import { Spinner } from '@/components/ui/spinner'
import { formatPaise } from '@/lib/money'
import { LoadError } from '@/transactions/LoadError'
import { useMonthlyTotals } from './dashboardQueries'

const MonthlyChart = lazy(() => import('./MonthlyChart'))

/** Income and expenses of the last 12 months, as a chart and as a table (DASH-6). */
export function MonthlyOverview() {
  const { data: totals, isPending, isFetching, refetch } = useMonthlyTotals()

  if (!totals) {
    return isPending ? (
      <Spinner className="size-6" />
    ) : (
      <LoadError
        message="Couldn't load your monthly totals."
        retrying={isFetching}
        onRetry={() => void refetch()}
      />
    )
  }
  if (totals.every(({ income, expenses }) => income === 0 && expenses === 0)) {
    return <p className="text-muted-foreground">No income or expenses in the last 12 months.</p>
  }
  return (
    <>
      <ul aria-hidden className="mb-2 flex gap-4 text-xs text-muted-foreground">
        <li className="flex items-center gap-1.5">
          <span className="size-2.5 rounded-xs bg-chart-1" /> Income
        </li>
        <li className="flex items-center gap-1.5">
          <span className="size-2.5 rounded-xs bg-chart-2" /> Expenses
        </li>
      </ul>
      <div className="h-65">
        <Suspense fallback={<Spinner className="size-6" />}>
          <MonthlyChart totals={totals} />
        </Suspense>
      </div>
      <details className="mt-2">
        <summary className="w-fit cursor-pointer rounded-lg py-3 outline-none focus-visible:ring-3 focus-visible:ring-ring md:py-2">
          Show as table
        </summary>
        <div className="overflow-x-auto">
          <table className="w-full tabular-nums">
            <thead className="text-muted-foreground">
              <tr className="border-b">
                <th scope="col" className="py-2 pr-4 text-left font-normal">
                  Month
                </th>
                <th scope="col" className="py-2 pr-4 text-right font-normal">
                  Income
                </th>
                <th scope="col" className="py-2 text-right font-normal">
                  Expenses
                </th>
              </tr>
            </thead>
            <tbody className="divide-y">
              {totals.map(({ month, income, expenses }) => (
                <tr key={month}>
                  <th scope="row" className="py-2 pr-4 text-left font-normal whitespace-nowrap">
                    {format(parseISO(month), 'MMM yyyy')}
                  </th>
                  <td className="py-2 pr-4 text-right">{formatPaise(income)}</td>
                  <td className="py-2 text-right">{formatPaise(expenses)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </>
  )
}
