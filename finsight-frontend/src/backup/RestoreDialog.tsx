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
} from '@/components/ui/alert-dialog'
import { transactionCount } from '@/categories/transactionCount'
import { formatDate } from '@/lib/date'
import { errorMessage } from '@/lib/formErrors'
import { type Backup, useRestoreBackup } from './backupQueries'

/** Says what is in the backup, and asks for confirmation before it replaces all data (UX-4). */
export function RestoreDialog({
  backup,
  open,
  onOpenChange,
  onRestored,
}: {
  backup: Backup
  open: boolean
  onOpenChange: (open: boolean) => void
  onRestored: () => void
}) {
  const restore = useRestoreBackup()
  const accounts = backup.accounts.length
  const categories = backup.categories.length

  const close = () => {
    onOpenChange(false)
    restore.reset()
  }

  const onRestore = () =>
    restore.mutate(backup, {
      onSuccess: () => {
        close()
        onRestored()
        toast.success('Backup restored')
      },
    })

  return (
    // Stays open while restoring, because closing it wouldn't stop the restore.
    <AlertDialog open={open} onOpenChange={(next) => !next && !restore.isPending && close()}>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>Replace all your data?</AlertDialogTitle>
          <AlertDialogDescription>
            This backup from {formatDate(backup.createdAt)} has {accounts}{' '}
            {accounts === 1 ? 'account' : 'accounts'}, {categories}{' '}
            {categories === 1 ? 'category' : 'categories'} and{' '}
            {transactionCount(backup.transactions.length)}. It will replace everything that is in
            Finsight now. This can't be undone.
          </AlertDialogDescription>
        </AlertDialogHeader>
        <FormError message={restore.error ? errorMessage(restore.error) : undefined} />
        <AlertDialogFooter>
          <AlertDialogCancel className="h-11 md:h-10" disabled={restore.isPending}>
            Cancel
          </AlertDialogCancel>
          <SubmitButton
            type="button"
            variant="destructive"
            pending={restore.isPending}
            onClick={onRestore}
          >
            Restore
          </SubmitButton>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  )
}
