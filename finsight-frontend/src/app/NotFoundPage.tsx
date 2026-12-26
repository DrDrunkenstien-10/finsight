import { Link } from 'react-router'

export function NotFoundPage() {
  return (
    <>
      <title>Page not found · Finsight</title>
      <h1 className="text-2xl font-semibold">Page not found</h1>
      <Link to="/" className="mt-4 inline-block underline underline-offset-4">
        Go to the dashboard
      </Link>
    </>
  )
}
