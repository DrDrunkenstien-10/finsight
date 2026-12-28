import { CheckIcon } from 'lucide-react'
import { cn } from '@/lib/utils'
import { MIN_PASSWORD_LENGTH, newPasswordSchema } from './passwordSchema'

/** Counts towards the minimum length while a new password is typed. */
export function PasswordLength({ password }: { password: string }) {
  const { length } = password
  const ok = newPasswordSchema.safeParse(password).success
  const progress = Math.min(length / MIN_PASSWORD_LENGTH, 1)

  return (
    <div className="flex items-center gap-3 text-sm text-muted-foreground">
      <div aria-hidden className="h-1.5 flex-1 overflow-hidden rounded-full bg-muted">
        <div
          className={cn(
            'h-full rounded-full transition-all duration-200 motion-reduce:transition-none',
            ok ? 'bg-green-600 dark:bg-green-500' : 'bg-muted-foreground',
          )}
          style={{ width: `${progress * 100}%` }}
        />
      </div>
      <p
        className={cn(
          'flex items-center gap-1 tabular-nums',
          ok && 'text-green-700 dark:text-green-400',
        )}
      >
        {ok && <CheckIcon aria-hidden className="size-4" />}
        {length < MIN_PASSWORD_LENGTH
          ? `${length} of ${MIN_PASSWORD_LENGTH} characters`
          : `${length} characters`}
      </p>
      {/* Announced once, rather than on every key press. */}
      <span role="status" className="sr-only">
        {ok && 'Password is long enough'}
      </span>
    </div>
  )
}
