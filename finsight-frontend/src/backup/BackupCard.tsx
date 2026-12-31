import { DownloadIcon } from 'lucide-react'
import { FormError } from '@/components/FormError'
import { SubmitButton } from '@/components/SubmitButton'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Separator } from '@/components/ui/separator'
import { errorMessage } from '@/lib/formErrors'
import { useDownloadBackup } from './backupQueries'
import { RestoreForm } from './RestoreForm'

/** Downloads all data as a file, and restores it from one (DATA-1, DATA-2). */
export function BackupCard() {
  const download = useDownloadBackup()

  return (
    <Card className="max-w-lg [--card-spacing:--spacing(5)]">
      <CardHeader>
        <CardTitle>
          <h2>Backup and restore</h2>
        </CardTitle>
        <CardDescription>
          A backup has all your accounts, categories and transactions, but not your login. The file
          isn't encrypted, so keep it somewhere safe.
        </CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col gap-5">
        <FormError message={download.error ? errorMessage(download.error) : undefined} />
        <SubmitButton
          type="button"
          className="self-start px-4"
          pending={download.isPending}
          onClick={() => download.mutate()}
        >
          {!download.isPending && <DownloadIcon aria-hidden />}
          Download backup
        </SubmitButton>
        <Separator />
        <RestoreForm />
      </CardContent>
    </Card>
  )
}
