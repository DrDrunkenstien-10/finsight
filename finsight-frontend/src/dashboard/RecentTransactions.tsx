import { Spinner } from '@/components/ui/spinner'
import { LoadError } from '@/transactions/LoadError'
import { TransactionRow } from '@/transactions/TransactionRow'
import { useTransactions } from '@/transactions/transactionQueries'

/** The newest transactions, whatever the period (DASH-8). */
export function RecentTransactions() {
  const { data, isPending, isFetching, refetch } = useTransactions('size=5')

  if (!data) {
    return isPending ? (
      <Spinner className="mx-4 size-6" />
    ) : (
      <div className="px-4">
        <LoadError
          message="Couldn't load your transactions."
          retrying={isFetching}
          onRetry={() => void refetch()}
        />
      </div>
    )
  }
  if (data.items.length === 0) {
    return (
      <p className="px-4 text-muted-foreground">
        No transactions yet. Add your first one to start tracking your money.
      </p>
    )
  }
  return (
    <ul aria-label="Recent transactions" className="divide-y border-t">
      {data.items.map((transaction) => (
        <TransactionRow key={transaction.id} transaction={transaction} />
      ))}
    </ul>
  )
}
