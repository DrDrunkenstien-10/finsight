import { type Location, Navigate, Outlet, useLocation } from 'react-router'
import { Button } from '@/components/ui/button'
import { Spinner } from '@/components/ui/spinner'
import { OfflineMessage } from '@/pwa/OfflineMessage'
import { useOnline } from '@/pwa/useOnline'
import { useAuthStatus } from './authQueries'

type Screen = 'setup' | 'login' | 'app'

/** Shows its child routes only when `screen` is where the user should be; otherwise redirects there. */
export function AuthGate({ screen }: { screen: Screen }) {
  const { data: status, isError, refetch } = useAuthStatus()
  const online = useOnline()
  const location = useLocation()

  if (!status) {
    return (
      <main className="mx-auto flex min-h-dvh max-w-md flex-col justify-center p-8 text-center">
        <title>Finsight</title>
        {!online ? (
          <OfflineMessage />
        ) : isError ? (
          <>
            <h1 className="text-2xl font-semibold">Can't reach Finsight</h1>
            <p className="my-4 text-muted-foreground">The server didn't answer.</p>
            <Button className="self-center" onClick={() => void refetch()}>
              Try again
            </Button>
          </>
        ) : (
          // Fades in late, so that a fast answer doesn't cause a flash.
          <Spinner className="mx-auto size-6 animate-[spin_1s_linear_infinite,fade-in_300ms_400ms_both] text-muted-foreground" />
        )}
      </main>
    )
  }

  const target: Screen = status.setupRequired ? 'setup' : status.username ? 'app' : 'login'
  if (target === screen) return <Outlet />
  if (target === 'setup') return <Navigate to="/setup" replace />
  if (target === 'login') {
    // Come back here after an expired session, but start afresh after signing out (AUTH-11, DASH-1).
    const comeBack = screen === 'app' && !status.signedOutByUser
    return <Navigate to="/login" replace state={comeBack ? { from: location } : null} />
  }
  const from = (location.state as { from?: Location } | null)?.from
  return <Navigate to={from ?? '/'} replace />
}
