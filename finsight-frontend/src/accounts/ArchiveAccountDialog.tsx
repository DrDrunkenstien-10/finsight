import { type ReactElement, type RefObject, useRef, useState } from 'react'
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
import { formatPaise } from '@/lib/money'
import type { Account } from './accountQueries'

/** Warns that an account that still holds money leaves the accounts total. */
export function ArchiveAccountDialog({
  account,
  trigger,
  pending,
  onArchive,
  focusAfterArchive,
}: {
  account: Account
  trigger: ReactElement
  pending: boolean
  /** Resolves to whether the account was archived. */
  onArchive: () => Promise<boolean>
  /** Gets the focus after archiving, because the trigger is gone then. */
  focusAfterArchive: RefObject<HTMLElement | null>
}) {
  const [open, setOpen] = useState(false)
  const archived = useRef(false)

  const archive = async () => {
    archived.current = await onArchive()
    if (archived.current) setOpen(false)
  }

  return (
    <AlertDialog open={open} onOpenChange={setOpen}>
      <AlertDialogTrigger render={trigger} />
      <AlertDialogContent finalFocus={() => (archived.current ? focusAfterArchive.current : true)}>
        <AlertDialogHeader>
          <AlertDialogTitle className="wrap-anywhere">Archive “{account.name}”?</AlertDialogTitle>
          <AlertDialogDescription>
            Its balance of {formatPaise(account.balance)} will leave the total on this page, but
            still count in your net worth. You can restore the account later.
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel className="h-11 md:h-10">Cancel</AlertDialogCancel>
          <SubmitButton type="button" pending={pending} onClick={() => void archive()}>
            Archive
          </SubmitButton>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  )
}
