import { type ReactElement, type RefObject, useRef, useState } from 'react'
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
import { errorMessage } from '@/lib/formErrors'
import { type Account, useDeleteAccount } from './accountQueries'

/** Asks for confirmation before deleting an account without transactions (ACC-5). */
export function DeleteAccountDialog({
  account,
  trigger,
  focusAfterDelete,
}: {
  account: Account
  trigger: ReactElement
  /** Gets the focus after deleting, because the trigger is gone then. */
  focusAfterDelete: RefObject<HTMLElement | null>
}) {
  const [open, setOpen] = useState(false)
  const deleted = useRef(false)
  const deleteAccount = useDeleteAccount(account.id)

  const onDelete = () =>
    deleteAccount.mutate(undefined, {
      onSuccess: () => {
        deleted.current = true
        setOpen(false)
        toast.success('Account deleted')
      },
    })

  return (
    <AlertDialog
      open={open}
      onOpenChange={(next) => {
        if (next) deleteAccount.reset()
        setOpen(next)
      }}
    >
      <AlertDialogTrigger render={trigger} />
      <AlertDialogContent finalFocus={() => (deleted.current ? focusAfterDelete.current : true)}>
        <AlertDialogHeader>
          <AlertDialogTitle className="wrap-anywhere">Delete “{account.name}”?</AlertDialogTitle>
          <AlertDialogDescription>This can't be undone.</AlertDialogDescription>
        </AlertDialogHeader>
        <FormError message={deleteAccount.error ? errorMessage(deleteAccount.error) : undefined} />
        <AlertDialogFooter>
          <AlertDialogCancel className="h-11 md:h-10">Cancel</AlertDialogCancel>
          <SubmitButton
            type="button"
            variant="destructive"
            pending={deleteAccount.isPending}
            onClick={onDelete}
          >
            Delete
          </SubmitButton>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  )
}
