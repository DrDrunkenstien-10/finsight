import { PlusIcon } from 'lucide-react'
import { memo } from 'react'
import { CategoryNameDialog } from '@/categories/CategoryNameDialog'
import type { Category, CategoryKind } from '@/categories/categoryQueries'
import { Button } from '@/components/ui/button'
import { Checkbox } from '@/components/ui/checkbox'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { formatDate } from '@/lib/date'
import { formatPaise } from '@/lib/money'
import { cn } from '@/lib/utils'
import { amountStyles } from '@/transactions/amountStyles'
import type { PreviewRow } from './importQueries'

const typeLabels = { EXPENSE: 'Expense', INCOME: 'Income', TRANSFER: 'Transfer' }

interface ReviewRowProps {
  row: PreviewRow
  account: string
  toAccount?: string
  /** Why the row is left out, if it is. */
  status?: string
  disabled: boolean
  included: boolean
  /** Undefined for transfers, which have no category. */
  categoryId?: string
  categories: Category[]
  onTick: (id: string, value: boolean) => void
  onCategory: (id: string, value: string) => void
  /** Rejects if the category can't be saved. */
  onNewCategory: (id: string, name: string, kind: CategoryKind) => Promise<unknown>
}

/** One payment to review. Memoised, because a statement can have hundreds. */
export const ReviewRow = memo(function ReviewRow({
  row,
  account,
  toAccount,
  status,
  disabled,
  included,
  categoryId,
  categories,
  onTick,
  onCategory,
  onNewCategory,
}: ReviewRowProps) {
  const { upiTransactionId: id, type, date, amount, description } = row
  const { sign, className } = amountStyles[type]
  const name = `${description}, ${formatDate(date)}, ${formatPaise(amount)}`

  return (
    <li className="flex items-start gap-4 px-4 py-3">
      <Checkbox
        className="mt-1"
        aria-label={`Import ${name}`}
        checked={included}
        disabled={disabled}
        onCheckedChange={(checked) => onTick(id, checked)}
      />
      <div className={cn('grid min-w-0 flex-1 gap-2', !included && 'opacity-70')}>
        <div className="flex items-start justify-between gap-4">
          <div className="min-w-0">
            <p className="wrap-anywhere">{description}</p>
            <p className="text-xs wrap-anywhere text-muted-foreground">
              {[
                formatDate(date),
                typeLabels[type],
                toAccount ? `${account} → ${toAccount}` : account,
              ].join(' · ')}
            </p>
            {status && <p className="text-xs font-medium wrap-anywhere">{status}</p>}
          </div>
          <p className={cn('shrink-0 font-medium tabular-nums', className)}>
            {sign}
            {formatPaise(amount)}
          </p>
        </div>
        {type !== 'TRANSFER' && !disabled && (
          <div className="flex gap-2">
            <NativeSelect
              aria-label={`Category for ${name}`}
              className="w-full max-w-xs min-w-0 [&>select]:h-11 [&>select]:text-base md:[&>select]:h-9 md:[&>select]:text-sm"
              value={categoryId}
              onChange={(event) => onCategory(id, event.target.value)}
            >
              {categories
                .filter(({ kind }) => kind === type)
                .map((category) => (
                  <NativeSelectOption key={category.id} value={category.id}>
                    {category.name}
                  </NativeSelectOption>
                ))}
            </NativeSelect>
            <CategoryNameDialog
              title={`Add ${type.toLowerCase()} category`}
              submitLabel="Add category"
              trigger={
                <Button
                  variant="outline"
                  className="h-11 md:h-9"
                  aria-label={`New category for ${name}`}
                >
                  <PlusIcon aria-hidden />
                  New
                </Button>
              }
              onSave={(newName) => onNewCategory(id, newName, type)}
            />
          </div>
        )}
      </div>
    </li>
  )
})
