import { zodResolver } from '@hookform/resolvers/zod'
import { type ReactElement, useId, useState } from 'react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import { FormError } from '@/components/FormError'
import { FormField } from '@/components/FormField'
import { SubmitButton } from '@/components/SubmitButton'
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from '@/components/ui/dialog'
import { Field, FieldError, FieldGroup, FieldLabel } from '@/components/ui/field'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { showServerErrors } from '@/lib/formErrors'
import { paiseToText, parsePaise } from '@/lib/money'
import type { Account, AccountDetails } from './accountQueries'

/** ₹1 lakh crore, the backend's limit. */
const MAX_PAISE = 100_000_000_000_000

const schema = z.object({
  name: z.string().trim().min(1, 'Enter a name').max(100, 'Use at most 100 characters'),
  type: z.enum(['BANK', 'CASH']),
  openingBalance: z.string().transform((text, context) => {
    const paise = parsePaise(text)
    if (paise !== null && Math.abs(paise) <= MAX_PAISE) return paise
    context.addIssue(
      paise === null ? 'Enter an amount such as 1250.50' : 'Use at most ₹1 lakh crore',
    )
    return z.NEVER
  }),
})

interface AccountFormProps {
  /** The account to edit, or none to add one. */
  account?: Account
  /** Rejects if the account can't be saved. */
  onSave: (details: AccountDetails) => Promise<unknown>
}

/** Asks for an account's details, to add or edit it. */
export function AccountDialog({
  trigger,
  account,
  onSave,
}: AccountFormProps & { trigger: ReactElement }) {
  const [open, setOpen] = useState(false)

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={trigger} />
      <DialogContent>
        <DialogHeader>
          <DialogTitle className="pr-8 leading-snug wrap-anywhere">
            {account ? `Edit “${account.name}”` : 'Add account'}
          </DialogTitle>
        </DialogHeader>
        {/* Mounted only while open, so it always starts fresh. */}
        <AccountForm
          account={account}
          onSave={async (details) => {
            await onSave(details)
            setOpen(false)
          }}
        />
      </DialogContent>
    </Dialog>
  )
}

function AccountForm({ account, onSave }: AccountFormProps) {
  const typeId = useId()
  const { register, handleSubmit, setError, formState } = useForm({
    resolver: zodResolver(schema),
    defaultValues: {
      name: account?.name ?? '',
      type: account?.type ?? 'BANK',
      openingBalance: account ? paiseToText(account.openingBalance) : '0',
    },
  })
  const { errors, isSubmitting } = formState

  const onSubmit = handleSubmit(async (details) => {
    try {
      await onSave(details)
    } catch (error) {
      showServerErrors(error, setError, {
        name: 'Name',
        type: 'Type',
        openingBalance: 'Opening balance',
      })
    }
  })

  return (
    <form noValidate onSubmit={(event) => void onSubmit(event)}>
      <FieldGroup>
        <FormField
          label="Name"
          autoComplete="off"
          error={errors.name?.message}
          {...register('name')}
        />
        <Field data-invalid={!!errors.type}>
          <FieldLabel htmlFor={typeId}>Type</FieldLabel>
          <NativeSelect
            id={typeId}
            className="w-full [&>select]:h-11 [&>select]:text-base md:[&>select]:h-10 md:[&>select]:text-sm"
            aria-invalid={!!errors.type}
            aria-describedby={errors.type && `${typeId}-error`}
            {...register('type')}
          >
            <NativeSelectOption value="BANK">Bank</NativeSelectOption>
            <NativeSelectOption value="CASH">Cash</NativeSelectOption>
          </NativeSelect>
          {errors.type && <FieldError id={`${typeId}-error`}>{errors.type.message}</FieldError>}
        </Field>
        {/* No inputMode: the decimal keypad of some phones has no minus key. */}
        <FormField
          label="Opening balance (₹)"
          hint="The balance before the first transaction you record here. Use a minus if overdrawn."
          autoComplete="off"
          onFocus={(event) => event.target.select()}
          error={errors.openingBalance?.message}
          {...register('openingBalance')}
        />
        <FormError message={errors.root?.message} />
        <SubmitButton pending={isSubmitting}>{account ? 'Save' : 'Add account'}</SubmitButton>
      </FieldGroup>
    </form>
  )
}
