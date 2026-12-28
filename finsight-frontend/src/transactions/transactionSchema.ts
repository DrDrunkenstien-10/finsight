import { z } from 'zod'
import { MAX_PAISE, parsePaise } from '@/lib/money'
import type { TransactionDetails } from './transactionQueries'

/** The backend's limits. */
export const MIN_DATE = '1900-01-01'
export const MAX_DATE = '2099-12-31'

/**
 * Checks what was typed and turns it into the backend's format. It is a single step, so that every
 * mistake shows at once and fields that the type doesn't use are ignored.
 */
export const transactionSchema = z
  .object({
    type: z.enum(['EXPENSE', 'INCOME', 'TRANSFER']),
    amount: z.string(),
    date: z.string(),
    accountId: z.string(),
    toAccountId: z.string(),
    categoryId: z.string(),
    description: z.string().trim(),
    note: z.string().trim(),
  })
  .transform((input, context): TransactionDetails => {
    const refuse = (field: keyof typeof input, message: string) =>
      context.addIssue({ code: 'custom', path: [field], message })
    const transfer = input.type === 'TRANSFER'

    const amount = parsePaise(input.amount)
    if (amount === null) refuse('amount', 'Enter an amount such as 1250.50')
    else if (amount <= 0) refuse('amount', 'Enter an amount greater than zero')
    else if (amount > MAX_PAISE) refuse('amount', 'Use at most ₹1 lakh crore')

    if (!input.date) refuse('date', 'Enter a date')
    else if (input.date < MIN_DATE || input.date > MAX_DATE || input.date.length !== 10)
      refuse('date', 'Use a year between 1900 and 2099')

    if (!input.accountId) refuse('accountId', 'Choose an account')
    if (transfer && !input.toAccountId) refuse('toAccountId', 'Choose an account')
    else if (transfer && input.toAccountId === input.accountId)
      refuse('toAccountId', 'Choose a different account')
    if (!transfer && !input.categoryId) refuse('categoryId', 'Choose a category')

    if (input.description.length > 500) refuse('description', 'Use at most 500 characters')
    if (input.note.length > 2000) refuse('note', 'Use at most 2,000 characters')

    return {
      type: input.type,
      date: input.date,
      amount: amount ?? 0,
      accountId: Number(input.accountId),
      ...(transfer
        ? { toAccountId: Number(input.toAccountId) }
        : { categoryId: Number(input.categoryId) }),
      description: input.description,
      note: input.note,
    }
  })
