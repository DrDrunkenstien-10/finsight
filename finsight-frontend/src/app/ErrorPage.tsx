import { Button } from '@/components/ui/button'

export function ErrorPage() {
  return (
    <main className="mx-auto max-w-md p-8 text-center">
      <title>Something went wrong · Finsight</title>
      <h1 className="text-2xl font-semibold">Something went wrong</h1>
      <p className="my-4 text-muted-foreground">Reload the page to try again.</p>
      <Button onClick={() => window.location.reload()}>Reload</Button>
    </main>
  )
}
