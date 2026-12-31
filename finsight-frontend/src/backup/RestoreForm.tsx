import { type FormEvent, useRef, useState } from 'react'
import { FormField } from '@/components/FormField'
import { Button } from '@/components/ui/button'
import { FieldGroup } from '@/components/ui/field'
import type { Backup } from './backupQueries'
import { readBackup } from './readBackup'
import { RestoreDialog } from './RestoreDialog'

/** Reads the chosen file in the browser. Nothing is sent until the user confirms. */
export function RestoreForm() {
  const form = useRef<HTMLFormElement>(null)
  const [file, setFile] = useState<File>()
  const [fileError, setFileError] = useState<string>()
  const [backup, setBackup] = useState<Backup>()
  const [confirming, setConfirming] = useState(false)

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault()
    if (!file) {
      setFileError('Choose a file')
      return
    }
    try {
      setBackup(await readBackup(file))
      setConfirming(true)
    } catch {
      setFileError("This file isn't a Finsight backup")
    }
  }

  return (
    <form ref={form} noValidate onSubmit={(event) => void onSubmit(event)}>
      <FieldGroup>
        <FormField
          label="Backup file"
          type="file"
          accept="application/json,.json"
          hint="Restoring replaces everything that is in Finsight now."
          error={fileError}
          onChange={(event) => {
            setFile(event.target.files?.[0])
            setFileError(undefined)
          }}
        />
        <Button type="submit" variant="outline" className="h-11 self-start px-4 md:h-10">
          Restore…
        </Button>
      </FieldGroup>
      {backup && (
        <RestoreDialog
          backup={backup}
          open={confirming}
          onOpenChange={setConfirming}
          onRestored={() => {
            form.current?.reset()
            setFile(undefined)
          }}
        />
      )}
    </form>
  )
}
