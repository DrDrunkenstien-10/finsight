import { LogOutIcon } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { useOnline } from '@/pwa/useOnline'
import { useSignOut } from './authQueries'

export function SignOutButton() {
  const signOut = useSignOut()
  const online = useOnline()

  return (
    <Button
      variant="ghost"
      size="icon"
      aria-label="Sign out"
      title="Sign out"
      className="size-11 md:size-9"
      disabled={!online || signOut.isPending}
      onClick={() =>
        signOut.mutate(undefined, {
          onError: () => toast.error("Couldn't sign out. Try again."),
        })
      }
    >
      <LogOutIcon aria-hidden />
    </Button>
  )
}
