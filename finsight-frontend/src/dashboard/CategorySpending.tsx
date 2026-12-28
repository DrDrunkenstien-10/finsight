import { useId, useState } from 'react'
import { Link } from 'react-router'
import { Button } from '@/components/ui/button'
import { formatPaise } from '@/lib/money'
import type { Summary } from './dashboardQueries'

const COLLAPSED_COUNT = 8

/** Ranked bars. Each category opens its transactions of the period (DASH-5). */
export function CategorySpending({ summary }: { summary: Summary }) {
  const { spendingByCategory: categories, expenses, range } = summary
  const listId = useId()
  const [expanded, setExpanded] = useState(false)

  if (categories.length === 0) {
    return <p className="text-muted-foreground">No spending in this period.</p>
  }
  const shown = expanded ? categories : categories.slice(0, COLLAPSED_COUNT)
  const largest = categories[0].amount

  return (
    <>
      <ul id={listId} aria-label="Spending by category" className="-mx-2">
        {shown.map(({ categoryId, name, amount }) => (
          <li key={categoryId}>
            <Link
              to={`/transactions?${new URLSearchParams({ categoryId: String(categoryId), ...range })}`}
              className="grid min-h-11 content-center gap-1.5 rounded-lg px-2 py-1.5 outline-none hover:bg-accent focus-visible:ring-3 focus-visible:ring-ring"
            >
              <span className="flex items-baseline justify-between gap-4">
                <span className="min-w-0 wrap-anywhere">{name}</span>
                <span className="shrink-0 tabular-nums">
                  <span className="font-medium">{formatPaise(amount)}</span>{' '}
                  <span className="inline-block min-w-9 text-right text-muted-foreground">
                    {shareText(amount / expenses)}
                  </span>
                </span>
              </span>
              <span
                aria-hidden
                className="block h-2 min-w-0.5 rounded-r-sm bg-chart-2"
                style={{ width: `${(amount / largest) * 100}%` }}
              />
            </Link>
          </li>
        ))}
      </ul>
      {categories.length > COLLAPSED_COUNT && (
        <Button
          variant="ghost"
          className="mt-2 -ml-2.5 h-11 md:h-9"
          aria-expanded={expanded}
          aria-controls={listId}
          onClick={() => setExpanded(!expanded)}
        >
          {expanded ? 'Show fewer' : `Show all ${categories.length}`}
        </Button>
      )}
    </>
  )
}

function shareText(share: number): string {
  return share < 0.01 ? '<1%' : `${Math.round(share * 100)}%`
}
