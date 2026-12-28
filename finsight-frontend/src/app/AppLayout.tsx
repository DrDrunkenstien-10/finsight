import { PlusIcon } from 'lucide-react'
import { Link, Outlet, useMatch } from 'react-router'
import { SignOutButton } from '@/auth/SignOutButton'
import { buttonVariants } from '@/components/ui/button'
import { cn } from '@/lib/utils'
import { returnState } from '@/transactions/returnToPrevious'
import { OfflineMessage } from '@/pwa/OfflineMessage'
import { useOnline } from '@/pwa/useOnline'
import { BottomNav } from './BottomNav'
import { primaryNav, secondaryNav } from './navigation'
import { SideNavLink } from './SideNavLink'
import { ThemeMenu } from './ThemeMenu'

export function AppLayout() {
  const online = useOnline()
  // The add and edit forms, whose fields a floating button would cover.
  const onTransactionForm = useMatch('/transactions/:id') !== null

  return (
    <div className="min-h-dvh md:grid md:grid-cols-[14rem_1fr]">
      <a
        href="#main"
        className="sr-only z-20 rounded-lg bg-background p-3 focus:not-sr-only focus:fixed focus:top-2 focus:left-2"
      >
        Skip to content
      </a>

      <aside className="hidden border-r bg-sidebar p-3 md:block">
        <div className="sticky top-3">
          <p className="px-3 py-2 text-lg font-semibold">Finsight</p>
          <nav aria-label="Sidebar" className="mt-2 flex flex-col gap-1">
            {[...primaryNav, ...secondaryNav].map((item) => (
              <SideNavLink key={item.to} item={item} />
            ))}
          </nav>
        </div>
      </aside>

      <div className="min-w-0 pb-[calc(9rem+env(safe-area-inset-bottom))] md:pb-0">
        <header className="flex items-center gap-2 border-b px-4 pt-[env(safe-area-inset-top)] md:justify-end md:px-6">
          <p className="flex-1 text-lg font-semibold md:hidden">Finsight</p>
          {/* One link: a floating button on phones, a header button on larger screens. */}
          <Link
            to="/transactions/new"
            state={returnState}
            aria-label="Add transaction"
            className={cn(
              buttonVariants(),
              'fixed right-4 bottom-[calc(4.5rem+env(safe-area-inset-bottom))] z-10 size-14 rounded-full shadow-lg md:static md:h-9 md:w-auto md:rounded-lg md:px-3 md:shadow-none',
              onTransactionForm && 'max-md:hidden',
            )}
          >
            <PlusIcon aria-hidden className="size-6 md:size-4" />
            <span className="hidden md:inline">Add transaction</span>
          </Link>
          <div className="flex py-1.5 md:py-3">
            <ThemeMenu />
            <SignOutButton />
          </div>
        </header>

        <main id="main" tabIndex={-1} className="mx-auto max-w-6xl p-4 outline-none md:p-6">
          {!online && <OfflineMessage />}
          {/* Hidden rather than unmounted, so a brief dropout doesn't lose a half-filled form. */}
          <div hidden={!online}>
            <Outlet />
          </div>
        </main>
      </div>

      <BottomNav />
    </div>
  )
}
