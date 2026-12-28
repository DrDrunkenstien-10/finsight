import { EyeIcon, EyeOffIcon } from 'lucide-react'
import { type ComponentProps, type ReactNode, useId, useState } from 'react'
import { Field, FieldDescription, FieldError, FieldLabel } from '@/components/ui/field'
import {
  InputGroup,
  InputGroupAddon,
  InputGroupButton,
  InputGroupInput,
} from '@/components/ui/input-group'

interface FormFieldProps extends ComponentProps<'input'> {
  label: string
  hint?: string
  /** Shown below the input and part of its description, even while there is an error. */
  children?: ReactNode
  error?: string
}

/**
 * A labelled input. An error takes the place of the hint, and screen readers announce either. Password
 * fields get a button that shows what was typed.
 */
export function FormField({ label, hint, error, type, children, ...props }: FormFieldProps) {
  const id = useId()
  const [revealed, setRevealed] = useState(false)
  const isPassword = type === 'password'
  const messageId = `${id}-message`
  const detailsId = `${id}-details`
  const describedBy = [children && detailsId, (error || hint) && messageId]
    .filter(Boolean)
    .join(' ')

  return (
    <Field data-invalid={!!error}>
      <FieldLabel htmlFor={id}>{label}</FieldLabel>
      <InputGroup className="h-11 md:h-10">
        <InputGroupInput
          id={id}
          type={isPassword && revealed ? 'text' : type}
          aria-invalid={!!error}
          aria-describedby={describedBy || undefined}
          {...props}
        />
        {isPassword && (
          <InputGroupAddon align="inline-end">
            <InputGroupButton
              size="icon-sm"
              aria-label={`Show ${label.toLowerCase()}`}
              aria-pressed={revealed}
              // Keeps the focus, and the phone keyboard, on the input.
              onMouseDown={(event) => event.preventDefault()}
              onClick={() => setRevealed(!revealed)}
            >
              {revealed ? <EyeOffIcon aria-hidden /> : <EyeIcon aria-hidden />}
            </InputGroupButton>
          </InputGroupAddon>
        )}
      </InputGroup>
      {children && <div id={detailsId}>{children}</div>}
      {hint && !error && <FieldDescription id={messageId}>{hint}</FieldDescription>}
      {error && (
        <FieldError
          id={messageId}
          className="animate-in duration-200 fade-in slide-in-from-top-1 motion-reduce:animate-none"
        >
          {error}
        </FieldError>
      )}
    </Field>
  )
}
