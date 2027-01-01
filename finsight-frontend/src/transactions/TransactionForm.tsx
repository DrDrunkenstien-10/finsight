import { zodResolver } from '@hookform/resolvers/zod'
import { PlusIcon } from 'lucide-react'
import { type ReactNode, useId, useState } from 'react'
import { flushSync } from 'react-dom'
import { useForm, useWatch } from 'react-hook-form'
import { Link } from 'react-router'
import { toast } from 'sonner'
import { type Account, useAccounts } from '@/accounts/accountQueries'
import { CategoryNameDialog } from '@/categories/CategoryNameDialog'
import {
  type Category,
  type CategoryKind,
  useCategories,
  useCreateCategory,
} from '@/categories/categoryQueries'
import { FormError } from '@/components/FormError'
import { FormField } from '@/components/FormField'
import { SelectField } from '@/components/SelectField'
import { SubmitButton } from '@/components/SubmitButton'
import { Button } from '@/components/ui/button'
import {
  Field,
  FieldError,
  FieldGroup,
  FieldLabel,
  FieldLegend,
  FieldSet,
} from '@/components/ui/field'
import { NativeSelectOption } from '@/components/ui/native-select'
import { Spinner } from '@/components/ui/spinner'
import { Textarea } from '@/components/ui/textarea'
import { todayIso } from '@/lib/date'
import { showServerErrors } from '@/lib/formErrors'
import { paiseToText } from '@/lib/money'
import { getLastAccount } from './lastAccount'
import { LoadError } from './LoadError'
import type { Transaction, TransactionDetails, TransactionType } from './transactionQueries'
import { MAX_DATE, MIN_DATE, transactionSchema } from './transactionSchema'

const types: { value: TransactionType; label: string }[] = [
  { value: 'EXPENSE', label: 'Expense' },
  { value: 'INCOME', label: 'Income' },
  { value: 'TRANSFER', label: 'Transfer' },
]

const linkClass = 'font-medium underline underline-offset-4'

interface TransactionFormProps {
  /** The transaction to edit, or none to add one. */
  transaction?: Transaction
  /** Rejects if the transaction can't be saved. */
  onSave: (details: TransactionDetails) => Promise<unknown>
  /** Further actions, shown beside the submit button. */
  children?: ReactNode
}

/** Asks for a transaction's details, once the accounts and categories to choose from are loaded. */
export function TransactionForm(props: TransactionFormProps) {
  const accounts = useAccounts()
  const categories = useCategories()

  if (accounts.data && categories.data) {
    const { transaction } = props
    // An archived account is only offered if the transaction already uses it.
    const usable = accounts.data.filter(
      ({ id, archived }) =>
        !archived || id === transaction?.account.id || id === transaction?.toAccount?.id,
    )
    if (usable.length === 0) {
      return (
        <p className="text-muted-foreground">
          You need an account first.{' '}
          <Link to="/accounts" className={linkClass}>
            Go to Accounts
          </Link>
        </p>
      )
    }
    return <LoadedForm {...props} accounts={usable} categories={categories.data} />
  }
  if (accounts.isPending || categories.isPending) return <Spinner className="size-6" />
  return (
    <LoadError
      message="Couldn't load your accounts and categories."
      retrying={accounts.isFetching || categories.isFetching}
      onRetry={() => {
        void accounts.refetch()
        void categories.refetch()
      }}
    />
  )
}

function LoadedForm({
  transaction,
  onSave,
  children,
  accounts,
  categories: loadedCategories,
}: TransactionFormProps & { accounts: Account[]; categories: Category[] }) {
  const noteId = useId()
  const createCategory = useCreateCategory()
  const [newCategory, setNewCategory] = useState<Category>()
  // Until the reloaded list has it.
  const categories =
    newCategory && !loadedCategories.some(({ id }) => id === newCategory.id)
      ? [...loadedCategories, newCategory]
      : loadedCategories
  const { register, control, handleSubmit, setError, setValue, getValues, formState } = useForm({
    resolver: zodResolver(transactionSchema),
    defaultValues: {
      type: transaction?.type ?? 'EXPENSE',
      amount: transaction ? paiseToText(transaction.amount) : '',
      date: transaction?.date ?? todayIso(),
      accountId: transaction ? String(transaction.account.id) : defaultAccount(accounts),
      toAccountId: String(transaction?.toAccount?.id ?? ''),
      categoryId: String(transaction?.category?.id ?? ''),
      description: transaction?.description ?? '',
      note: transaction?.note ?? '',
    },
  })
  const { errors, isSubmitting } = formState
  const type = useWatch({ control, name: 'type' })
  const transfer = type === 'TRANSFER'

  const onSubmit = handleSubmit(async (details) => {
    try {
      await onSave(details)
    } catch (error) {
      showServerErrors(error, setError, {
        type: 'Type',
        amount: 'Amount',
        date: 'Date',
        accountId: 'Account',
        toAccountId: 'Account',
        categoryId: 'Category',
        description: 'Description',
        note: 'Note',
      })
    }
  })

  /** Clears a category that isn't for the new type. A transfer only hides it, in case the user switches back. */
  const onTypeChange = (next: TransactionType) => {
    const chosen = categories.find(({ id }) => String(id) === getValues('categoryId'))
    if (next !== 'TRANSFER' && chosen && chosen.kind !== next) setValue('categoryId', '')
  }

  /** Adds a category and chooses it, keeping the rest of the form (CAT-7). */
  const onNewCategory = async (name: string, kind: CategoryKind) => {
    const created = await createCategory.mutateAsync({ name, kind })
    // The dropdown can only choose an option that it already shows.
    flushSync(() => setNewCategory(created))
    setValue('categoryId', String(created.id), { shouldValidate: true })
    toast.success('Category added')
  }

  const accountOptions = (
    <>
      <NativeSelectOption value="">Choose an account</NativeSelectOption>
      {accounts.map((account) => (
        <NativeSelectOption key={account.id} value={account.id}>
          {account.name}
        </NativeSelectOption>
      ))}
    </>
  )

  return (
    <form noValidate className="max-w-lg" onSubmit={(event) => void onSubmit(event)}>
      <FieldGroup>
        <FieldSet>
          <FieldLegend variant="label">Type</FieldLegend>
          <div className="grid grid-cols-3 gap-1 rounded-lg bg-muted p-1">
            {types.map(({ value, label }) => (
              <label
                key={value}
                className="flex min-h-11 cursor-pointer items-center justify-center rounded-md text-sm text-muted-foreground has-checked:bg-background has-checked:font-medium has-checked:text-foreground has-checked:shadow-sm has-focus-visible:ring-3 has-focus-visible:ring-ring md:min-h-9"
              >
                <input
                  type="radio"
                  value={value}
                  className="sr-only"
                  {...register('type', { onChange: () => onTypeChange(value) })}
                />
                {label}
              </label>
            ))}
          </div>
          {errors.type && <FieldError>{errors.type.message}</FieldError>}
        </FieldSet>
        <FormField
          label="Amount (₹)"
          inputMode="decimal"
          autoComplete="off"
          error={errors.amount?.message}
          {...register('amount')}
        />
        <FormField
          label="Date"
          type="date"
          min={MIN_DATE}
          max={MAX_DATE}
          error={errors.date?.message}
          {...register('date')}
        />
        <SelectField
          label={transfer ? 'From account' : 'Account'}
          error={errors.accountId?.message}
          {...register('accountId')}
        >
          {accountOptions}
        </SelectField>
        {transfer ? (
          <>
            <SelectField
              key="toAccountId"
              label="To account"
              error={errors.toAccountId?.message}
              {...register('toAccountId')}
            >
              {accountOptions}
            </SelectField>
            {accounts.length < 2 && (
              <p className="text-sm text-muted-foreground">
                A transfer needs two accounts.{' '}
                <Link to="/accounts" className={linkClass}>
                  Go to Accounts
                </Link>
              </p>
            )}
          </>
        ) : (
          <SelectField
            key="categoryId"
            label="Category"
            error={errors.categoryId?.message}
            action={
              <CategoryNameDialog
                title={`Add ${type.toLowerCase()} category`}
                submitLabel="Add category"
                trigger={
                  <Button variant="outline" className="h-11 md:h-10" aria-label="New category">
                    <PlusIcon aria-hidden />
                    New
                  </Button>
                }
                onSave={(name) => onNewCategory(name, type)}
              />
            }
            {...register('categoryId')}
          >
            <NativeSelectOption value="">Choose a category</NativeSelectOption>
            {categories
              .filter(({ kind }) => kind === type)
              .map((category) => (
                <NativeSelectOption key={category.id} value={category.id}>
                  {category.name}
                </NativeSelectOption>
              ))}
          </SelectField>
        )}
        <FormField
          label="Description (optional)"
          autoComplete="off"
          error={errors.description?.message}
          {...register('description')}
        />
        <Field data-invalid={!!errors.note}>
          <FieldLabel htmlFor={noteId}>Note (optional)</FieldLabel>
          <Textarea
            id={noteId}
            aria-invalid={!!errors.note}
            aria-describedby={errors.note && `${noteId}-error`}
            {...register('note')}
          />
          {errors.note && <FieldError id={`${noteId}-error`}>{errors.note.message}</FieldError>}
        </Field>
        <FormError message={errors.root?.message} />
        <div className="flex gap-3">
          <SubmitButton pending={isSubmitting} className="flex-1">
            {transaction ? 'Save' : 'Add transaction'}
          </SubmitButton>
          {children}
        </div>
      </FieldGroup>
    </form>
  )
}

/** The last account used, or else the only one there is. */
function defaultAccount(accounts: Account[]): string {
  const last = getLastAccount()
  if (last && accounts.some(({ id }) => String(id) === last)) return last
  return accounts.length === 1 ? String(accounts[0].id) : ''
}
