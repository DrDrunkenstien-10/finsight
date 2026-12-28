import { useState } from 'react'
import { Link } from 'react-router'
import { useAccounts } from '@/accounts/accountQueries'
import { useCategories } from '@/categories/categoryQueries'
import { Button } from '@/components/ui/button'
import { Spinner } from '@/components/ui/spinner'
import { LoadError } from '@/transactions/LoadError'
import type { Preview } from './importQueries'
import { ReviewForm } from './ReviewForm'
import { UploadForm } from './UploadForm'

const linkClass = 'font-medium underline underline-offset-4'

/** Imports a Google Pay statement: upload, review, summary. Leaving the page forgets the statement. */
export function ImportPage() {
  return (
    <>
      <title>Import · Finsight</title>
      <h1 className="mb-6 text-2xl font-semibold tracking-tight">Import</h1>
      <ImportSteps />
    </>
  )
}

function ImportSteps() {
  const accounts = useAccounts()
  const categories = useCategories()
  const [preview, setPreview] = useState<Preview>()
  const [imported, setImported] = useState<number>()

  if (!accounts.data || !categories.data) {
    if (accounts.isPending || categories.isPending) return <Spinner className="size-6" />
    return (
      <LoadError
        message="Couldn't load your accounts and categories."
        retrying={accounts.isFetching || categories.isFetching}
        onRetry={() => {
          void accounts.refetch()
          void categories.refetch()
        }}
      />
    )
  }

  const active = accounts.data.filter(({ archived }) => !archived)
  if (active.length === 0) {
    return (
      <p className="text-muted-foreground">
        You need an account first.{' '}
        <Link to="/accounts" className={linkClass}>
          Go to Accounts
        </Link>
      </p>
    )
  }

  if (!preview) return <UploadForm onRead={setPreview} />

  const startAgain = () => {
    setPreview(undefined)
    setImported(undefined)
  }
  if (imported === undefined) {
    return (
      <ReviewForm
        preview={preview}
        accounts={active}
        categories={categories.data}
        onImported={setImported}
        onCancel={startAgain}
      />
    )
  }
  return (
    <div className="grid max-w-lg justify-items-start gap-4">
      <div role="status">
        <h2 className="mb-2 font-medium">Import finished</h2>
        <ul className="text-muted-foreground">
          <li>Imported: {imported}</li>
          <li>Skipped: {preview.rows.length - imported}</li>
          <li>Could not be read: {preview.unreadable.length}</li>
        </ul>
      </div>
      <Link to="/transactions" className={linkClass}>
        Go to Transactions
      </Link>
      <Button variant="outline" className="h-11 md:h-10" onClick={startAgain}>
        Import another statement
      </Button>
    </div>
  )
}
