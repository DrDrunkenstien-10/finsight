import { toast } from 'sonner'
import { setLastAccount } from './lastAccount'
import { useReturnToPrevious } from './returnToPrevious'
import { TransactionForm } from './TransactionForm'
import { useCreateTransaction } from './transactionQueries'

export function AddTransactionPage() {
  const createTransaction = useCreateTransaction()
  const returnToPrevious = useReturnToPrevious()

  return (
    <>
      <title>Add transaction · Finsight</title>
      <h1 className="mb-6 text-2xl font-semibold tracking-tight">Add transaction</h1>
      <TransactionForm
        onSave={async (details) => {
          await createTransaction.mutateAsync(details)
          setLastAccount(details.accountId)
          toast.success('Transaction added')
          returnToPrevious()
        }}
      />
    </>
  )
}
