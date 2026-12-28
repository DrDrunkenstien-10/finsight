import { type ReactElement, useState } from 'react'
import { toast } from 'sonner'
import { FormError } from '@/components/FormError'
import { SubmitButton } from '@/components/SubmitButton'
import {
  AlertDialog,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from '@/components/ui/alert-dialog'
import { formatDate } from '@/lib/date'
import { errorMessage } from '@/lib/formErrors'
import { formatPaise } from '@/lib/money'
import { type Transaction, useDeleteTransaction } from './transactionQueries'

/** Asks for confirmation before deleting a transaction (TXN-4). */
export function DeleteTransactionDialog({
  transaction,
  trigger,
  onDeleted,
}: {
  transaction: Transaction
  trigger: ReactElement
  onDeleted: () => void
}) {
  const [open, setOpen] = useState(false)
  const deleteTransaction = useDeleteTransaction(transaction.id)

  const onDelete = () =>
    deleteTransaction.mutate(undefined, {
      onSuccess: () => {
        toast.success('Transaction deleted')
        onDeleted()
      },
    })

  return (
    <AlertDialog
      open={open}
      onOpenChange={(next) => {
        if (next) deleteTransaction.reset()
        setOpen(next)
      }}
    >
      <AlertDialogTrigger render={trigger} />
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>Delete this transaction?</AlertDialogTitle>
          <AlertDialogDescription>
            {formatPaise(transaction.amount)} on {formatDate(transaction.date)}. This can't be
            undone.
          </AlertDialogDescription>
        </AlertDialogHeader>
        <FormError
          message={deleteTransaction.error ? errorMessage(deleteTransaction.error) : undefined}
        />
        <AlertDialogFooter>
          <AlertDialogCancel className="h-11 md:h-10">Cancel</AlertDialogCancel>
          <SubmitButton
            type="button"
            variant="destructive"
            pending={deleteTransaction.isPending}
            onClick={onDelete}
          >
            Delete
          </SubmitButton>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  )
}
