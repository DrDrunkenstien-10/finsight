import { TriangleAlertIcon } from 'lucide-react'
import { type FormEvent, useCallback, useMemo, useState } from 'react'
import { toast } from 'sonner'
import type { Account } from '@/accounts/accountQueries'
import { ApiError } from '@/api/client'
import { type Category, type CategoryKind, useCreateCategory } from '@/categories/categoryQueries'
import { FormError } from '@/components/FormError'
import { SelectField } from '@/components/SelectField'
import { SubmitButton } from '@/components/SubmitButton'
import { Alert, AlertDescription } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { NativeSelectOption } from '@/components/ui/native-select'
import { errorMessage } from '@/lib/formErrors'
import { formatPaise } from '@/lib/money'
import { type Preview, type PreviewRow, useImportStatement } from './importQueries'
import { ReviewRow } from './ReviewRow'
import { blockedReason, isPossibleDuplicate, type Matches } from './rowStatus'

interface ReviewFormProps {
  preview: Preview
  /** Only the active ones. */
  accounts: Account[]
  categories: Category[]
  onImported: (count: number) => void
  onCancel: () => void
}

/** Shows what was read from a statement. Nothing is saved until the user confirms (GPAY-4). */
export function ReviewForm({
  preview,
  accounts,
  categories: loadedCategories,
  onImported,
  onCancel,
}: ReviewFormProps) {
  const { bankAccounts, rows, unreadable, sent, received } = preview
  const [matches, setMatches] = useState<Matches>(() =>
    Object.fromEntries(
      bankAccounts.map(({ name, accountId }) => [
        name,
        accounts.some(({ id }) => id === accountId) ? String(accountId) : '',
      ]),
    ),
  )
  // Both by UPI transaction ID, and only what the user changed.
  const [ticked, setTicked] = useState<Record<string, boolean>>({})
  const [chosenCategories, setChosenCategories] = useState<Record<string, string>>({})
  const [newCategories, setNewCategories] = useState<Category[]>([])
  const { mutateAsync: createCategory } = useCreateCategory()
  const save = useImportStatement()

  // With the new ones that the reloaded list doesn't have yet. Memoised for the rows.
  const categories = useMemo(
    () => [
      ...loadedCategories,
      ...newCategories.filter((created) => !loadedCategories.some(({ id }) => id === created.id)),
    ],
    [loadedCategories, newCategories],
  )

  const onTick = useCallback(
    (id: string, value: boolean) => setTicked((current) => ({ ...current, [id]: value })),
    [],
  )
  const onCategory = useCallback(
    (id: string, value: string) => setChosenCategories((current) => ({ ...current, [id]: value })),
    [],
  )

  /** Adds a category and chooses it for one row, keeping the other choices (CAT-7). */
  const onNewCategory = useCallback(
    async (id: string, name: string, kind: CategoryKind) => {
      const created = await createCategory({ name, kind })
      setNewCategories((current) => [...current, created])
      onCategory(id, String(created.id))
      toast.success('Category added')
    },
    [createCategory, onCategory],
  )

  const accountName = (bankAccount: string) =>
    accounts.find(({ id }) => String(id) === matches[bankAccount])?.name ?? bankAccount
  const uncategorised = (kind: CategoryKind) =>
    String(categories.find((category) => category.system && category.kind === kind)?.id ?? '')

  const reviewed = rows.map((row) => {
    const blocked = blockedReason(row, matches)
    const duplicate = !blocked && isPossibleDuplicate(row, matches)
    return {
      row,
      blocked,
      duplicate,
      included: !blocked && (ticked[row.upiTransactionId] ?? !duplicate),
      categoryId:
        row.type === 'TRANSFER'
          ? undefined
          : (chosenCategories[row.upiTransactionId] ?? uncategorised(row.type)),
    }
  })
  const included = reviewed.filter((item) => item.included)

  const onSubmit = (event: FormEvent) => {
    event.preventDefault()
    save.mutate(
      {
        matches: Object.entries(matches)
          .filter(([, accountId]) => accountId)
          .map(([bankAccount, accountId]) => ({ bankAccount, accountId: Number(accountId) })),
        transactions: included.map(({ row, categoryId }) => ({
          upiTransactionId: row.upiTransactionId,
          details: toDetails(row, matches, categoryId),
        })),
      },
      { onSuccess: ({ imported }) => onImported(imported) },
    )
  }

  return (
    <form noValidate className="grid gap-6" onSubmit={onSubmit}>
      <TotalWarning label="sent" {...sent} />
      <TotalWarning label="received" {...received} />

      {bankAccounts.length > 0 && (
        <section className="grid max-w-lg gap-4">
          <h2 className="font-medium">Match your bank accounts</h2>
          {bankAccounts.map(({ name }) => (
            <SelectField
              key={name}
              label={name}
              value={matches[name]}
              onChange={(event) => setMatches({ ...matches, [name]: event.target.value })}
            >
              <NativeSelectOption value="">Choose an account</NativeSelectOption>
              {accounts.map((account) => (
                <NativeSelectOption key={account.id} value={account.id}>
                  {account.name}
                </NativeSelectOption>
              ))}
            </SelectField>
          ))}
        </section>
      )}

      <section className="grid gap-4">
        <h2 className="font-medium">Review the transactions</h2>
        {rows.length === 0 ? (
          <p className="text-muted-foreground">There are no transactions to import.</p>
        ) : (
          <Card className="py-0">
            <CardContent className="px-0">
              <ul aria-label="Transactions to import" className="divide-y">
                {reviewed.map(({ row, blocked, duplicate, included, categoryId }) => (
                  <ReviewRow
                    key={row.upiTransactionId}
                    row={row}
                    account={accountName(row.bankAccount)}
                    toAccount={row.toBankAccount ? accountName(row.toBankAccount) : undefined}
                    status={blocked ?? (duplicate ? 'Possible duplicate' : undefined)}
                    disabled={!!blocked}
                    included={included}
                    categoryId={categoryId}
                    categories={categories}
                    onTick={onTick}
                    onCategory={onCategory}
                    onNewCategory={onNewCategory}
                  />
                ))}
              </ul>
            </CardContent>
          </Card>
        )}
      </section>

      {unreadable.length > 0 && (
        <section className="grid gap-4">
          <h2 className="font-medium">Could not be read</h2>
          <Card className="py-0">
            <CardContent className="px-0">
              <ul aria-label="Could not be read" className="divide-y">
                {unreadable.map(({ text, reason }, index) => (
                  <li key={index} className="px-4 py-2">
                    <p className="wrap-anywhere">{text}</p>
                    <p className="text-xs text-muted-foreground">{reason}</p>
                  </li>
                ))}
              </ul>
            </CardContent>
          </Card>
        </section>
      )}

      <FormError message={save.error ? saveErrorMessage(save.error) : undefined} />
      <div className="flex max-w-lg gap-3">
        <SubmitButton
          pending={save.isPending}
          disabled={save.isPending || included.length === 0}
          className="flex-1"
        >
          Import {included.length} {included.length === 1 ? 'transaction' : 'transactions'}
        </SubmitButton>
        <Button
          type="button"
          variant="outline"
          className="h-11 md:h-10"
          disabled={save.isPending}
          onClick={onCancel}
        >
          Cancel
        </Button>
      </div>
    </form>
  )
}

/** Tells the user if rows may be missing (GPAY-13). */
function TotalWarning({
  label,
  stated,
  read,
}: {
  label: string
  stated: number | null
  read: number
}) {
  if (stated === null || stated === read) return null
  return (
    <Alert>
      <TriangleAlertIcon aria-hidden />
      <AlertDescription>
        The statement says you {label} {formatPaise(stated)}, but the transactions below add up to{' '}
        {formatPaise(read)}. Some may be missing.
      </AlertDescription>
    </Alert>
  )
}

function toDetails(row: PreviewRow, matches: Matches, categoryId?: string) {
  const { type, date, amount, description, bankAccount, toBankAccount } = row
  return {
    type,
    date,
    amount,
    description,
    accountId: Number(matches[bankAccount]),
    ...(type === 'TRANSFER' && toBankAccount
      ? { toAccountId: Number(matches[toBankAccount]) }
      : { categoryId: Number(categoryId) }),
  }
}

/** A 400 can only mean that something changed after the page was loaded, for example on another device. */
function saveErrorMessage(error: Error): string {
  return error instanceof ApiError && error.status === 400
    ? 'An account or category has changed. Nothing was saved. Check your choices and try again.'
    : errorMessage(error)
}
