/** Stands in for a feature page until that feature is built. */
export function PlaceholderPage({ title }: { title: string }) {
  return (
    <>
      <title>{`${title} · Finsight`}</title>
      <h1 className="text-2xl font-semibold">{title}</h1>
      <p className="mt-2 text-muted-foreground">This page hasn't been built yet.</p>
    </>
  )
}
