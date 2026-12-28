import { Link } from 'react-router'
import { formatDate } from '@/lib/date'
import { formatPaise } from '@/lib/money'
import { cn } from '@/lib/utils'
import { amountStyles } from './amountStyles'
import { returnState } from './returnToPrevious'
import type { Transaction } from './transactionQueries'

/** A list item that opens the transaction. */
export function TransactionRow({ transaction }: { transaction: Transaction }) {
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
