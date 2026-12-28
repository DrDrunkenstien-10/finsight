import type { LucideIcon } from 'lucide-react'
import type { ComponentProps } from 'react'
import { Button } from '@/components/ui/button'

/** An icon button for an action on one row of a list. */
export function RowButton({
  label,
  icon: Icon,
  ...props
}: { label: string; icon: LucideIcon } & ComponentProps<typeof Button>) {
  return (
    <Button
      variant="ghost"
      size="icon"
      aria-label={label}
      title={label}
      className="size-11 text-muted-foreground md:size-9"
      {...props}
    >
      <Icon aria-hidden />
    </Button>
  )
}
