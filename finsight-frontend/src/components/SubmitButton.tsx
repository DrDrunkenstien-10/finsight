import type { ComponentProps } from 'react'
import { Button } from '@/components/ui/button'
import { Spinner } from '@/components/ui/spinner'
import { cn } from '@/lib/utils'

/** Shows a spinner and blocks a second submit while the request is running. */
export function SubmitButton({
  pending,
  className,
  children,
  ...props
}: ComponentProps<typeof Button> & { pending: boolean }) {
  return (
    <Button type="submit" disabled={pending} className={cn('h-11 md:h-10', className)} {...props}>
      {pending && <Spinner />}
      {children}
    </Button>
  )
}
