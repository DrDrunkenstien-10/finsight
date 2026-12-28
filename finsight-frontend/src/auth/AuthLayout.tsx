import type { ReactNode } from 'react'
import { ThemeMenu } from '@/app/ThemeMenu'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { OfflineMessage } from '@/pwa/OfflineMessage'
import { useOnline } from '@/pwa/useOnline'

interface AuthLayoutProps {
  title: string
  description: string
  children: ReactNode
}

/** The frame of the setup and sign-in pages. */
export function AuthLayout({ title, description, children }: AuthLayoutProps) {
  const online = useOnline()

  return (
    <div className="flex min-h-dvh flex-col bg-muted/50 pt-[env(safe-area-inset-top)] pb-[env(safe-area-inset-bottom)] dark:bg-background">
      <title>{`${title} · Finsight`}</title>
      <div className="flex justify-end p-2">
        <ThemeMenu />
      </div>
      <main className="mx-auto flex w-full max-w-md flex-1 animate-in flex-col justify-center px-4 pb-16 duration-300 fade-in slide-in-from-bottom-2 motion-reduce:animate-none">
        <div className="mb-6 flex items-center justify-center gap-2.5">
          <img src="/icon.svg" alt="" className="size-9 rounded-lg dark:ring-1 dark:ring-border" />
          <p className="text-xl font-semibold tracking-tight">Finsight</p>
        </div>
        <Card className="shadow-sm [--card-spacing:--spacing(6)]">
          <CardHeader className="text-center">
            <CardTitle>
              <h1 className="text-xl font-semibold tracking-tight">{title}</h1>
            </CardTitle>
            <CardDescription>{description}</CardDescription>
          </CardHeader>
          <CardContent>
            {!online && <OfflineMessage />}
            <div hidden={!online}>{children}</div>
          </CardContent>
        </Card>
      </main>
    </div>
  )
}
