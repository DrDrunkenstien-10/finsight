import { CircleAlertIcon } from 'lucide-react'
import { Alert, AlertDescription } from '@/components/ui/alert'

/** An error that belongs to the whole form rather than to one field. */
export function FormError({ message }: { message?: string }) {
  if (!message) return null
  return (
    <Alert
      variant="destructive"
      className="animate-in border-destructive/30 bg-destructive/5 duration-200 fade-in slide-in-from-top-1 motion-reduce:animate-none"
    >
      <CircleAlertIcon aria-hidden />
      <AlertDescription>{message}</AlertDescription>
    </Alert>
  )
}
