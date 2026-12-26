import { WifiOffIcon } from 'lucide-react'

export function OfflineMessage() {
  return (
    <div role="status" className="flex flex-col items-center gap-3 py-24 text-center">
      <WifiOffIcon aria-hidden className="size-10 text-muted-foreground" />
      <p className="text-lg font-medium">You're offline</p>
      <p className="text-muted-foreground">Finsight needs a connection to show your data.</p>
    </div>
  )
}
