import type { ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router'
import { Card, CardAction, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Spinner } from '@/components/ui/spinner'
import { formatPaise } from '@/lib/money'
import { cn } from '@/lib/utils'
import { LoadError } from '@/transactions/LoadError'
import { CategorySpending } from './CategorySpending'
import { type Summary, useSummary } from './dashboardQueries'
import { MonthlyOverview } from './MonthlyOverview'
import { readPeriod } from './period'
import { PeriodSelector } from './PeriodSelector'
import { RecentTransactions } from './RecentTransactions'

export function DashboardPage() {
  const [params] = useSearchParams()
  const period = readPeriod(params)
  const {
    data: summary,
    isError,
    isFetching,
    isPlaceholderData,
    refetch,
  } = useSummary(period.range)
  // Still the figures of the previous period.
  const outdated = cn('transition-opacity', isPlaceholderData && 'opacity-60')

  return (
    <>
      <title>Dashboard · Finsight</title>
      <h1 className="mb-6 text-2xl font-semibold tracking-tight">Dashboard</h1>
      <PeriodSelector period={period} />
      <div className="grid gap-4">
        {summary ? (
          <div className={outdated}>
            <SummaryCards summary={summary} />
          </div>
        ) : isError ? (
          <LoadError
            message="Couldn't load your summary."
            retrying={isFetching}
            onRetry={() => void refetch()}
          />
        ) : (
          period.range && <Spinner className="size-6" />
        )}
        <div className="grid items-start gap-4 lg:grid-cols-2">
          {summary && (
            <Section title="Spending by category">
              <div className={outdated}>
                <CategorySpending summary={summary} />
              </div>
            </Section>
          )}
          <Section title="Income and expenses, last 12 months">
            <MonthlyOverview />
          </Section>
        </div>
        <Card className="pb-0">
          <CardHeader>
            <CardTitle>
              <h2>Recent transactions</h2>
            </CardTitle>
            <CardAction>
              <Link
                to="/transactions"
                className="rounded-lg underline underline-offset-4 outline-none focus-visible:ring-3 focus-visible:ring-ring"
              >
                View all
              </Link>
            </CardAction>
          </CardHeader>
          <CardContent className="px-0 pb-0 not-has-[ul]:pb-4">
            <RecentTransactions />
          </CardContent>
        </Card>
      </div>
    </>
  )
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <Card className="min-w-0">
      <CardHeader>
        <CardTitle>
          <h2>{title}</h2>
        </CardTitle>
      </CardHeader>
      <CardContent>{children}</CardContent>
    </Card>
  )
}

/** The net worth is the current one, whatever the period (DASH-3). */
function SummaryCards({ summary }: { summary: Summary }) {
  const { netWorth, income, expenses, savingsRate } = summary
  const figures = [
    ['Net worth', formatPaise(netWorth), 'All accounts, now'],
    ['Income', formatPaise(income)],
    ['Expenses', formatPaise(expenses)],
    ['Savings rate', savingsRate === null ? '—' : `${savingsRate.toLocaleString('en-IN')}%`],
  ]
  return (
    <dl className="grid grid-cols-2 gap-4 lg:grid-cols-4">
      {figures.map(([label, value, hint]) => (
        <Card key={label} className="block">
          <dt className="px-4 text-muted-foreground">{label}</dt>
          <dd className="px-4">
            <span className="block text-lg font-semibold tracking-tight wrap-anywhere sm:text-2xl">
              {value}
            </span>
            {hint && <span className="text-xs text-muted-foreground">{hint}</span>}
          </dd>
        </Card>
      ))}
    </dl>
  )
}
