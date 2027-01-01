import { zodResolver } from '@hookform/resolvers/zod'
import { type ReactElement, useState } from 'react'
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
import { FieldGroup } from '@/components/ui/field'
import { showServerErrors } from '@/lib/formErrors'

const schema = z.object({
  name: z.string().trim().min(1, 'Enter a name').max(100, 'Use at most 100 characters'),
})

interface CategoryNameFormProps {
  initialName?: string
  submitLabel: string
  /** Rejects if the name can't be saved. */
  onSave: (name: string) => Promise<unknown>
}

/** Asks for a name, to add or rename a category. */
export function CategoryNameDialog({
  title,
  trigger,
  onSave,
  ...form
}: CategoryNameFormProps & { title: string; trigger: ReactElement }) {
  const [open, setOpen] = useState(false)

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger render={trigger} />
      <DialogContent>
        <DialogHeader>
          <DialogTitle className="pr-8 leading-snug wrap-anywhere">{title}</DialogTitle>
        </DialogHeader>
        {/* Mounted only while open, so it always starts fresh. */}
        <CategoryNameForm
          {...form}
          onSave={async (name) => {
            await onSave(name)
            setOpen(false)
          }}
        />
      </DialogContent>
    </Dialog>
  )
}

function CategoryNameForm({ initialName = '', submitLabel, onSave }: CategoryNameFormProps) {
  const { register, handleSubmit, setError, formState } = useForm({
    resolver: zodResolver(schema),
    defaultValues: { name: initialName },
  })
  const { errors, isSubmitting } = formState

  const onSubmit = handleSubmit(async ({ name }) => {
    try {
      await onSave(name)
    } catch (error) {
      showServerErrors(error, setError, { name: 'Name' })
    }
  })

  return (
    <form
      noValidate
      onSubmit={(event) => {
        // React also passes the event to a form around the dialog, which would submit that one too.
        event.stopPropagation()
        void onSubmit(event)
      }}
    >
      <FieldGroup>
        <FormField
          label="Name"
          autoComplete="off"
          error={errors.name?.message}
          {...register('name')}
        />
        <FormError message={errors.root?.message} />
        <SubmitButton pending={isSubmitting}>{submitLabel}</SubmitButton>
      </FieldGroup>
    </form>
  )
}
