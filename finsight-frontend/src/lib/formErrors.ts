import type { FieldValues, Path, UseFormSetError } from 'react-hook-form'
import { ApiError } from '@/api/client'

/**
 * Shows a failed request in the form: field errors beside their fields, anything else as the
 * form's root error. `labels` names the form's fields, because the backend's messages are
 * fragments such as "must not be blank".
 */
export function showServerErrors<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
  labels: Partial<Record<Path<T>, string>>,
) {
  if (!(error instanceof ApiError)) {
    setError('root', { message: "Couldn't reach the server. Check your connection and try again." })
    return
  }
  const fieldErrors = (error.problem.errors ?? []) as { field: Path<T>; message: string }[]
  const known = fieldErrors.filter(({ field }) => labels[field])
  known.forEach(({ field, message }, index) =>
    setError(field, { message: `${labels[field]} ${message}` }, { shouldFocus: index === 0 }),
  )
  if (known.length === 0) setError('root', { message: error.message })
}
