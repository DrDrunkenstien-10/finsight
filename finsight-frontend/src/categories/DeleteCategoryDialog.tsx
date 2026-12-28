import { type ReactElement, type RefObject, useId, useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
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
import { Field, FieldError, FieldLabel } from '@/components/ui/field'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { showServerErrors } from '@/lib/formErrors'
import { type Category, useDeleteCategory } from './categoryQueries'
import { transactionCount } from './transactionCount'

interface DeleteCategoryDialogProps {
  category: Category
  /** The other categories of the same kind, which can take over the transactions. */
  targets: Category[]
  trigger: ReactElement
  /** Gets the focus after deleting, because the trigger is gone then. */
  focusAfterDelete: RefObject<HTMLElement | null>
}

/** Asks for confirmation and, if the category is in use, where to move its transactions (CAT-4). */
export function DeleteCategoryDialog({
  category,
  targets,
  trigger,
  focusAfterDelete,
}: DeleteCategoryDialogProps) {
  const [open, setOpen] = useState(false)
  const deleted = useRef(false)

  return (
    <AlertDialog open={open} onOpenChange={setOpen}>
      <AlertDialogTrigger render={trigger} />
      <AlertDialogContent finalFocus={() => (deleted.current ? focusAfterDelete.current : true)}>
        <DeleteCategoryForm
          category={category}
          targets={targets}
          onDeleted={() => {
            deleted.current = true
            setOpen(false)
            toast.success('Category deleted')
          }}
        />
      </AlertDialogContent>
    </AlertDialog>
  )
}

function DeleteCategoryForm({
  category,
  targets,
  onDeleted,
}: Pick<DeleteCategoryDialogProps, 'category' | 'targets'> & { onDeleted: () => void }) {
  const id = useId()
  const deleteCategory = useDeleteCategory(category.id)
  const { register, handleSubmit, setError, formState } = useForm({
    defaultValues: { moveTo: '' },
  })
  const { errors, isSubmitting } = formState
  const inUse = category.transactionCount > 0

  const onSubmit = handleSubmit(async ({ moveTo }) => {
    try {
      await deleteCategory.mutateAsync(moveTo || undefined)
    } catch (error) {
      showServerErrors(error, setError, { moveTo: 'Category' })
      return
    }
    onDeleted()
  })

  return (
    <form noValidate className="grid gap-4" onSubmit={(event) => void onSubmit(event)}>
      <AlertDialogHeader>
        <AlertDialogTitle className="wrap-anywhere">Delete “{category.name}”?</AlertDialogTitle>
        <AlertDialogDescription>
          {inUse
            ? `It has ${transactionCount(category.transactionCount)}, which must move to another category first. This can't be undone.`
            : "This can't be undone."}
        </AlertDialogDescription>
      </AlertDialogHeader>
      {inUse && (
        <Field data-invalid={!!errors.moveTo}>
          <FieldLabel htmlFor={id}>Move transactions to</FieldLabel>
          <NativeSelect
            id={id}
            className="w-full [&>select]:h-11 [&>select]:text-base md:[&>select]:h-10 md:[&>select]:text-sm"
            aria-invalid={!!errors.moveTo}
            aria-describedby={errors.moveTo && `${id}-error`}
            {...register('moveTo', { required: 'Choose a category' })}
          >
            <NativeSelectOption value="">Choose a category</NativeSelectOption>
            {targets.map((target) => (
              <NativeSelectOption key={target.id} value={target.id}>
                {target.name}
              </NativeSelectOption>
            ))}
          </NativeSelect>
          {errors.moveTo && <FieldError id={`${id}-error`}>{errors.moveTo.message}</FieldError>}
        </Field>
      )}
      <FormError message={errors.root?.message} />
      <AlertDialogFooter>
        <AlertDialogCancel className="h-11 md:h-10">Cancel</AlertDialogCancel>
        <SubmitButton variant="destructive" pending={isSubmitting}>
          {inUse ? 'Move and delete' : 'Delete'}
        </SubmitButton>
      </AlertDialogFooter>
    </form>
  )
}
