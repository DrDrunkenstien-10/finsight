import type { TransactionType } from './transactionQueries'

/** The sign repeats what the colour says (UX-2). */
export const amountStyles: Record<TransactionType, { sign: string; className: string }> = {
  INCOME: { sign: '+', className: 'text-green-700 dark:text-green-400' },
  EXPENSE: { sign: '−', className: 'text-red-700 dark:text-red-400' },
  TRANSFER: { sign: '', className: '' },
}
