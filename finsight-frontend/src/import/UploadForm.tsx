import { type FormEvent, useState } from 'react'
import { FormError } from '@/components/FormError'
import { FormField } from '@/components/FormField'
import { SubmitButton } from '@/components/SubmitButton'
import { FieldGroup } from '@/components/ui/field'
import { errorMessage } from '@/lib/formErrors'
import { type Preview, usePreviewStatement } from './importQueries'

/** The backend's limit (GPAY-1). Checked here too, because the server may drop the connection. */
const MAX_BYTES = 5 * 1024 * 1024

export function UploadForm({ onRead }: { onRead: (preview: Preview) => void }) {
  const [file, setFile] = useState<File>()
  const [fileError, setFileError] = useState<string>()
  const preview = usePreviewStatement()

  const onSubmit = (event: FormEvent) => {
    event.preventDefault()
    const problem = findProblem(file)
    setFileError(problem)
    if (file && !problem) preview.mutate(file, { onSuccess: onRead })
  }

  return (
    <form noValidate className="max-w-lg" onSubmit={onSubmit}>
      <FieldGroup>
        <FormField
          label="Google Pay statement"
          type="file"
          accept="application/pdf,.pdf"
          hint="The monthly transaction statement, as a PDF of up to 5 MB. The file is not stored."
          error={fileError}
          onChange={(event) => {
            setFile(event.target.files?.[0])
            setFileError(undefined)
            preview.reset()
          }}
        />
        <FormError message={preview.error ? errorMessage(preview.error) : undefined} />
        <SubmitButton pending={preview.isPending}>Read statement</SubmitButton>
      </FieldGroup>
    </form>
  )
}

function findProblem(file?: File): string | undefined {
  if (!file) return 'Choose a file'
  if (file.type !== 'application/pdf' && !file.name.toLowerCase().endsWith('.pdf')) {
    return 'The file must be a PDF'
  }
  if (file.size > MAX_BYTES) return 'The file must be at most 5 MB'
  return undefined
}
