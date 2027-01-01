import { Link } from 'react-router'
import { toast } from 'sonner'
import { AccountDialog } from '@/accounts/AccountDialog'
import { useCreateAccount } from '@/accounts/accountQueries'
import { Button, buttonVariants } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { cn } from '@/lib/utils'

/** Takes the place of the figures until there is an account (DASH-10). */
export function WelcomeCard() {
  const createAccount = useCreateAccount()

  return (
    <Card className="max-w-lg [--card-spacing:--spacing(5)]">
      <CardHeader>
        <CardTitle>
          <h2>Welcome to Finsight</h2>
        </CardTitle>
        <CardDescription>
          Start by adding a bank account or your cash. Then you can add transactions or import them
          from Google Pay. If you used Finsight before, restore your backup instead.
        </CardDescription>
      </CardHeader>
      <CardContent className="flex flex-wrap gap-3">
        <AccountDialog
          trigger={<Button className="h-11 px-4 md:h-10">Add your first account</Button>}
          onSave={async (details) => {
            await createAccount.mutateAsync(details)
            toast.success('Account added')
          }}
        />
        <Link
          to="/settings"
          className={cn(buttonVariants({ variant: 'outline' }), 'h-11 px-4 md:h-10')}
        >
          Restore a backup
        </Link>
      </CardContent>
    </Card>
  )
}
