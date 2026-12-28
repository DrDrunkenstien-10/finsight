import { Trash2Icon } from 'lucide-react'
import { Link, useParams } from 'react-router'
import { toast } from 'sonner'
import { ApiError } from '@/api/client'
import { Button } from '@/components/ui/button'
import { Spinner } from '@/components/ui/spinner'
import { DeleteTransactionDialog } from './DeleteTransactionDialog'
import { LoadError } from './LoadError'
import { useReturnToPrevious } from './returnToPrevious'
import { TransactionForm } from './TransactionForm'
import { type Transaction, useTransaction, useUpdateTransaction } from './transactionQueries'

export function EditTransactionPage() {
  const { id = '' } = useParams()
  const { data: transaction, error, isFetching, refetch } = useTransaction(id)

  return (
    <>
      <title>Edit transaction · Finsight</title>
      <h1 className="mb-6 text-2xl font-semibold tracking-tight">Edit transaction</h1>
      {transaction ? (
        <EditForm key={transaction.id} transaction={transaction} />
      ) : !error ? (
        <Spinner className="size-6" />
      ) : error instanceof ApiError && error.status < 500 ? (
        <p className="text-muted-foreground">
          This transaction doesn't exist.{' '}
          <Link to="/transactions" className="font-medium underline underline-offset-4">
            Go to Transactions
          </Link>
        </p>
      ) : (
        <LoadError
          message="Couldn't load this transaction."
          retrying={isFetching}
          onRetry={() => void refetch()}
        />
      )}
    </>
  )
}

function EditForm({ transaction }: { transaction: Transaction }) {
  const updateTransaction = useUpdateTransaction(transaction.id)
  const returnToPrevious = useReturnToPrevious()

  return (
    <TransactionForm
      transaction={transaction}
      onSave={async (details) => {
        await updateTransaction.mutateAsync(details)
        toast.success('Transaction saved')
        returnToPrevious()
      }}
    >
      <DeleteTransactionDialog
        transaction={transaction}
        trigger={
          <Button variant="outline" className="h-11 md:h-10">
            <Trash2Icon aria-hidden />
            Delete
          </Button>
        }
        onDeleted={returnToPrevious}
      />
    </TransactionForm>
  )
}
