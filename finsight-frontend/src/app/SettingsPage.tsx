import { ChangePasswordForm } from '@/auth/ChangePasswordForm'
import { BackupCard } from '@/backup/BackupCard'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'

export function SettingsPage() {
  return (
    <>
      <title>Settings · Finsight</title>
      <h1 className="mb-6 text-2xl font-semibold tracking-tight">Settings</h1>
      <div className="flex flex-col gap-6">
        <Card className="max-w-lg [--card-spacing:--spacing(5)]">
          <CardHeader>
            <CardTitle>
              <h2>Change password</h2>
            </CardTitle>
            <CardDescription>Your other devices will be signed out.</CardDescription>
          </CardHeader>
          <CardContent>
            <ChangePasswordForm />
          </CardContent>
        </Card>
        <BackupCard />
      </div>
    </>
  )
}
