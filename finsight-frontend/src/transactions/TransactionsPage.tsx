import { Link, Navigate, useSearchParams } from 'react-router'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Spinner } from '@/components/ui/spinner'
import { formatDate } from '@/lib/date'
import { formatPaise } from '@/lib/money'
import { cn } from '@/lib/utils'
import { filterNames } from './filterNames'
import { LoadError } from './LoadError'
import { returnState } from './returnToPrevious'
import { TransactionFilters } from './TransactionFilters'
import { type Transaction, type TransactionType, useTransactions } from './transactionQueries'

/** The filters and the page are in the URL, so that Back and reloading keep them. */
export function TransactionsPage() {
  const [params, setParams] = useSearchParams()
  // The URL counts pages from 1, the backend from 0.
  const page = Math.max(1, Math.floor(Number(params.get('page'))) || 1)
  const filtered = filterNames.some((name) => params.get(name))
  const { data, isPending, isFetching, isPlaceholderData, refetch } = useTransactions(
    backendQuery(params, page),
  )

  const withPage = (next: number) => {
    const changed = new URLSearchParams(params)
    if (next > 1) changed.set('page', String(next))
    else changed.delete('page')
    return changed
  }

  // For example after deleting the only transaction of the last page.
  if (data && !isPlaceholderData && data.items.length === 0 && data.totalItems > 0) {
    const lastPage = Math.ceil(data.totalItems / data.size)
    return <Navigate to={{ search: withPage(lastPage).toString() }} replace />
  }

  return (
    <>
      <title>Transactions · Finsight</title>
      <h1 className="mb-6 text-2xl font-semibold tracking-tight">Transactions</h1>
      <TransactionFilters
        params={params}
        onChange={(filter, value) => {
          const changed = withPage(1)
          if (value) changed.set(filter, value)
          else changed.delete(filter)
          setParams(changed, { replace: true })
        }}
        onClear={() => setParams({}, { replace: true })}
      />
      {!data ? (
        isPending ? (
          <Spinner className="size-6" />
        ) : (
          <LoadError
            message="Couldn't load your transactions."
            retrying={isFetching}
            onRetry={() => void refetch()}
          />
        )
      ) : data.totalItems === 0 ? (
        <p role="status" className="text-muted-foreground">
          {filtered
            ? 'No transactions match these filters.'
            : 'No transactions yet. Add your first one to start tracking your money.'}
        </p>
      ) : (
        <div className={cn('transition-opacity', isPlaceholderData && 'opacity-60')}>
          <Card className="py-0">
            <CardContent className="px-0">
              <ul aria-label="Transactions" className="divide-y">
                {data.items.map((transaction) => (
                  <TransactionRow key={transaction.id} transaction={transaction} />
                ))}
              </ul>
            </CardContent>
          </Card>
          <nav aria-label="Pages" className="mt-4 flex items-center justify-between gap-2">
            <p role="status" className="text-sm text-muted-foreground tabular-nums">
              {rangeText(data.page * data.size, data.items.length, data.totalItems)}
            </p>
            {data.totalItems > data.size && (
              <div className="flex gap-2">
                <Button
                  variant="outline"
                  className="h-11 md:h-9"
                  disabled={isPlaceholderData || page === 1}
                  onClick={() => setParams(withPage(page - 1))}
                >
                  Previous
                </Button>
                <Button
                  variant="outline"
                  className="h-11 md:h-9"
                  disabled={isPlaceholderData || page * data.size >= data.totalItems}
                  onClick={() => setParams(withPage(page + 1))}
                >
                  Next
                </Button>
              </div>
            )}
          </nav>
        </div>
      )}
    </>
  )
}

/** The sign repeats what the colour says (UX-2). */
const amountStyles: Record<TransactionType, { sign: string; className: string }> = {
  INCOME: { sign: '+', className: 'text-green-700 dark:text-green-400' },
  EXPENSE: { sign: '−', className: 'text-red-700 dark:text-red-400' },
  TRANSFER: { sign: '', className: '' },
}

function TransactionRow({ transaction }: { transaction: Transaction }) {
  const { type, date, amount, account, toAccount, category, description, imported } = transaction
  const kind = category?.name ?? 'Transfer'
  const { sign, className } = amountStyles[type]
  const details = [
    formatDate(date),
    // Without a description, the title already says it.
    ...(description ? [kind] : []),
    toAccount ? `${account.name} → ${toAccount.name}` : account.name,
    ...(imported ? ['Imported'] : []),
  ]

  return (
    <li>
      <Link
        to={`/transactions/${transaction.id}`}
        state={returnState}
        className="flex min-h-14 items-center justify-between gap-4 px-4 py-2 outline-none hover:bg-accent focus-visible:ring-3 focus-visible:ring-ring focus-visible:ring-inset"
      >
        <div className="min-w-0">
          <p className="line-clamp-2 wrap-anywhere">{description || kind}</p>
          <p className="text-xs wrap-anywhere text-muted-foreground">{details.join(' · ')}</p>
        </div>
        <p className={cn('shrink-0 font-medium tabular-nums', className)}>
          {sign}
          {formatPaise(amount)}
        </p>
      </Link>
    </li>
  )
}

function backendQuery(params: URLSearchParams, page: number): string {
  const query = new URLSearchParams()
  for (const name of filterNames) {
    const value = params.get(name)
    if (value) query.set(name, value)
  }
  if (page > 1) query.set('page', String(page - 1))
  return query.toString()
}

/** For example "51–100 of 1,234". */
function rangeText(offset: number, count: number, total: number): string {
  const format = (value: number) => value.toLocaleString('en-IN')
  return `${format(offset + 1)}–${format(offset + count)} of ${format(total)}`
}
