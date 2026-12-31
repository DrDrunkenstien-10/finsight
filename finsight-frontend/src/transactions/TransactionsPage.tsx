import { DownloadIcon } from 'lucide-react'
import { Navigate, useSearchParams } from 'react-router'
import { toast } from 'sonner'
import { SubmitButton } from '@/components/SubmitButton'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Spinner } from '@/components/ui/spinner'
import { errorMessage } from '@/lib/formErrors'
import { cn } from '@/lib/utils'
import { filterNames } from './filterNames'
import { LoadError } from './LoadError'
import { TransactionFilters } from './TransactionFilters'
import { TransactionRow } from './TransactionRow'
import { useExportTransactions, useTransactions } from './transactionQueries'

/** The filters and the page are in the URL, so that Back and reloading keep them. */
export function TransactionsPage() {
  const [params, setParams] = useSearchParams()
  // The URL counts pages from 1, the backend from 0.
  const page = Math.max(1, Math.floor(Number(params.get('page'))) || 1)
  const filtered = filterNames.some((name) => params.get(name))
  const { data, isPending, isFetching, isPlaceholderData, refetch } = useTransactions(
    backendQuery(params, page),
  )
  const exportCsv = useExportTransactions()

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
      <div className="mb-6 flex min-h-11 items-center justify-between gap-2 md:min-h-10">
        <h1 className="text-2xl font-semibold tracking-tight">Transactions</h1>
        {!!data?.totalItems && (
          <SubmitButton
            type="button"
            variant="outline"
            pending={exportCsv.isPending}
            onClick={() =>
              // Without the page, because the file has all of them.
              exportCsv.mutate(backendQuery(params, 1), {
                onError: (error) => toast.error(errorMessage(error)),
              })
            }
          >
            {!exportCsv.isPending && <DownloadIcon aria-hidden />}
            Export CSV
          </SubmitButton>
        )}
      </div>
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
