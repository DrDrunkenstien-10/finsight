import { Link } from 'react-router'
import { buttonVariants } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { cn } from '@/lib/utils'
import { returnState } from '@/transactions/returnToPrevious'
import { useTransactions } from '@/transactions/transactionQueries'

const linkClass = cn(buttonVariants({ variant: 'outline' }), 'h-11 px-4 md:h-10')

/** Says how to get transactions in, until there is one (DASH-10). */
export function NextSteps() {
  // The same request as the recent transactions, so it is only sent once.
  const { data } = useTransactions('size=5')
  if (data?.totalItems !== 0) return null

  return (
    <Card>
      <CardHeader>
        <CardTitle>
          <h2>Next, add your transactions</h2>
        </CardTitle>
      </CardHeader>
      <CardContent className="flex flex-wrap gap-3">
        <Link to="/transactions/new" state={returnState} className={linkClass}>
          Add your first transaction
        </Link>
        <Link to="/import" className={linkClass}>
          Import a Google Pay statement
        </Link>
      </CardContent>
    </Card>
  )
}
