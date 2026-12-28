import { ArchiveIcon, ArchiveRestoreIcon, PencilIcon, PlusIcon, Trash2Icon } from 'lucide-react'
import { type RefObject, useRef } from 'react'
import { toast } from 'sonner'
import { FormError } from '@/components/FormError'
import { RowButton } from '@/components/RowButton'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Spinner } from '@/components/ui/spinner'
import { errorMessage } from '@/lib/formErrors'
import { formatPaise } from '@/lib/money'
import { AccountDialog } from './AccountDialog'
import {
  type Account,
  type AccountType,
  useAccounts,
  useCreateAccount,
  useSetArchived,
  useUpdateAccount,
} from './accountQueries'
import { ArchiveAccountDialog } from './ArchiveAccountDialog'
import { DeleteAccountDialog } from './DeleteAccountDialog'

const typeNames: Record<AccountType, string> = { BANK: 'Bank', CASH: 'Cash' }

export function AccountsPage() {
  const headingRef = useRef<HTMLHeadingElement>(null)
  const { data: accounts, isPending, isFetching, refetch } = useAccounts()
  const createAccount = useCreateAccount()

  return (
    <>
      <title>Accounts · Finsight</title>
      <div className="mb-6 flex min-h-11 max-w-3xl items-center justify-between gap-4 md:min-h-9">
        <h1
          ref={headingRef}
          tabIndex={-1}
          className="text-2xl font-semibold tracking-tight outline-none"
        >
          Accounts
        </h1>
        {accounts && (
          <AccountDialog
            trigger={
              <Button variant="outline" className="h-11 md:h-9">
                <PlusIcon aria-hidden />
                Add account
              </Button>
            }
            onSave={async (details) => {
              await createAccount.mutateAsync(details)
              toast.success('Account added')
            }}
          />
        )}
      </div>
      {accounts ? (
        <AccountLists accounts={accounts} headingRef={headingRef} />
      ) : isPending ? (
        <Spinner className="size-6" />
      ) : (
        <div className="grid max-w-lg justify-items-start gap-4">
          <FormError message="Couldn't load your accounts." />
          <Button variant="outline" disabled={isFetching} onClick={() => void refetch()}>
            Try again
          </Button>
        </div>
      )}
    </>
  )
}

interface ListProps {
  accounts: Account[]
  /** Gets the focus when the row that had it is gone. */
  headingRef: RefObject<HTMLElement | null>
}

function AccountLists({ accounts, headingRef }: ListProps) {
  if (accounts.length === 0) {
    return (
      <p className="text-muted-foreground">
        No accounts yet. Add your bank accounts and cash to track their balances.
      </p>
    )
  }
  const active = accounts.filter((account) => !account.archived)
  const archived = accounts.filter((account) => account.archived)
  const total = active.reduce((sum, account) => sum + account.balance, 0)

  return (
    <div className="grid max-w-3xl gap-6">
      <div>
        <p className="text-sm text-muted-foreground">Total balance</p>
        <p className="text-3xl font-semibold tracking-tight wrap-anywhere tabular-nums">
          {formatPaise(total)}
        </p>
      </div>
      <AccountSection title="Active" accounts={active} headingRef={headingRef} />
      {archived.length > 0 && (
        <AccountSection title="Archived" accounts={archived} headingRef={headingRef} />
      )}
    </div>
  )
}

function AccountSection({ title, accounts, headingRef }: ListProps & { title: string }) {
  return (
    <Card>
      <CardHeader>
        <CardTitle>
          <h2>{title}</h2>
        </CardTitle>
      </CardHeader>
      <CardContent>
        {accounts.length > 0 ? (
          <ul aria-label={`${title} accounts`} className="divide-y">
            {accounts.map((account) => (
              <AccountRow key={account.id} account={account} headingRef={headingRef} />
            ))}
          </ul>
        ) : (
          <p className="text-muted-foreground">No {title.toLowerCase()} accounts.</p>
        )}
      </CardContent>
    </Card>
  )
}

function AccountRow({
  account,
  headingRef,
}: {
  account: Account
  headingRef: RefObject<HTMLElement | null>
}) {
  const updateAccount = useUpdateAccount(account.id)
  const setArchived = useSetArchived(account.id)

  const changeArchived = async (archived: boolean) => {
    try {
      await setArchived.mutateAsync(archived)
    } catch (error) {
      toast.error(errorMessage(error))
      return false
    }
    toast.success(archived ? 'Account archived' : 'Account restored')
    // The row moves to the other list, which removes the button that was pressed.
    headingRef.current?.focus()
    return true
  }

  return (
    <li className="flex min-h-14 items-center gap-1 py-1">
      <div className="min-w-0 flex-1 sm:flex sm:items-center sm:justify-between sm:gap-4 sm:pr-2">
        <div className="min-w-0">
          <p className="wrap-anywhere">{account.name}</p>
          <p className="text-xs text-muted-foreground">{typeNames[account.type]}</p>
        </div>
        <p className="font-medium tabular-nums sm:shrink-0">{formatPaise(account.balance)}</p>
      </div>
      <AccountDialog
        account={account}
        trigger={<RowButton label={`Edit ${account.name}`} icon={PencilIcon} />}
        onSave={async (details) => {
          await updateAccount.mutateAsync(details)
          toast.success('Account saved')
        }}
      />
      {account.archived && (
        <RowButton
          label={`Restore ${account.name}`}
          icon={ArchiveRestoreIcon}
          disabled={setArchived.isPending}
          onClick={() => void changeArchived(false)}
        />
      )}
      {account.transactionCount === 0 ? (
        <DeleteAccountDialog
          account={account}
          trigger={<RowButton label={`Delete ${account.name}`} icon={Trash2Icon} />}
          focusAfterDelete={headingRef}
        />
      ) : account.archived ? null : account.balance === 0 ? (
        <RowButton
          label={`Archive ${account.name}`}
          icon={ArchiveIcon}
          disabled={setArchived.isPending}
          onClick={() => void changeArchived(true)}
        />
      ) : (
        <ArchiveAccountDialog
          account={account}
          trigger={<RowButton label={`Archive ${account.name}`} icon={ArchiveIcon} />}
          pending={setArchived.isPending}
          onArchive={() => changeArchived(true)}
          focusAfterArchive={headingRef}
        />
      )}
    </li>
  )
}
