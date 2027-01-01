import { type ComponentProps, type ReactNode, useId } from 'react'
import { Field, FieldError, FieldLabel } from '@/components/ui/field'
import { NativeSelect } from '@/components/ui/native-select'

interface SelectFieldProps extends Omit<ComponentProps<typeof NativeSelect>, 'size'> {
  label: string
  error?: string
  /** Shown beside the dropdown. */
  action?: ReactNode
}

/** A labelled dropdown. Its children are the options. */
export function SelectField({ label, error, action, ...props }: SelectFieldProps) {
  const id = useId()
  return (
    <Field data-invalid={!!error}>
      <FieldLabel htmlFor={id}>{label}</FieldLabel>
      <div className="flex gap-2">
        <NativeSelect
          id={id}
          className="w-full min-w-0 [&>select]:h-11 [&>select]:text-base md:[&>select]:h-10 md:[&>select]:text-sm"
          aria-invalid={!!error}
          aria-describedby={error && `${id}-error`}
          {...props}
        />
        {action}
      </div>
      {error && <FieldError id={`${id}-error`}>{error}</FieldError>}
    </Field>
  )
}
