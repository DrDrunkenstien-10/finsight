import { FormError } from '@/components/FormError'
import { Button } from '@/components/ui/button'

export function LoadError({
  message,
  retrying,
  onRetry,
}: {
  message: string
  retrying: boolean
  onRetry: () => void
}) {
  return (
    <div className="grid max-w-lg justify-items-start gap-4">
      <FormError message={message} />
      <Button variant="outline" disabled={retrying} onClick={onRetry}>
        Try again
      </Button>
    </div>
  )
}
