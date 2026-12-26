import { MenuIcon } from 'lucide-react'
import { useState } from 'react'
import { NavLink } from 'react-router'
import { Sheet, SheetContent, SheetHeader, SheetTitle, SheetTrigger } from '@/components/ui/sheet'
import { cn } from '@/lib/utils'
import { primaryNav, secondaryNav } from './navigation'
import { SideNavLink } from './SideNavLink'

const itemClass =
  'flex min-h-14 flex-1 flex-col items-center justify-center gap-1 text-xs text-muted-foreground outline-none focus-visible:ring-3 focus-visible:ring-inset focus-visible:ring-ring'

export function BottomNav() {
  const [moreOpen, setMoreOpen] = useState(false)

  return (
    <nav
      aria-label="Bottom bar"
      className="fixed inset-x-0 bottom-0 z-10 flex border-t bg-background pb-[env(safe-area-inset-bottom)] md:hidden"
    >
      {primaryNav.map((item) => (
        <NavLink
          key={item.to}
          to={item.to}
          end={item.to === '/'}
          className={({ isActive }) => cn(itemClass, isActive && 'font-semibold text-foreground')}
        >
          <item.icon aria-hidden className="size-5" />
          {item.label}
        </NavLink>
      ))}
      <Sheet open={moreOpen} onOpenChange={setMoreOpen}>
        <SheetTrigger className={itemClass}>
          <MenuIcon aria-hidden className="size-5" />
          More
        </SheetTrigger>
        <SheetContent side="bottom" className="pb-[env(safe-area-inset-bottom)]">
          <SheetHeader>
            <SheetTitle>More</SheetTitle>
          </SheetHeader>
          <nav aria-label="More" className="px-2 pb-4">
            {secondaryNav.map((item) => (
              <SideNavLink key={item.to} item={item} onClick={() => setMoreOpen(false)} />
            ))}
          </nav>
        </SheetContent>
      </Sheet>
    </nav>
  )
}
