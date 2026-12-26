import { NavLink } from 'react-router'
import { cn } from '@/lib/utils'
import type { NavItem } from './navigation'

export function SideNavLink({ item, onClick }: { item: NavItem; onClick?: () => void }) {
  return (
    <NavLink
      to={item.to}
      end={item.to === '/'}
      onClick={onClick}
      className={({ isActive }) =>
        cn(
          'flex min-h-11 items-center gap-3 rounded-lg px-3 text-sm outline-none hover:bg-accent focus-visible:ring-3 focus-visible:ring-ring md:min-h-9',
          isActive && 'bg-accent font-semibold',
        )
      }
    >
      <item.icon aria-hidden className="size-4" />
      {item.label}
    </NavLink>
  )
}
