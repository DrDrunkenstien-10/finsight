import {
  ArrowLeftRightIcon,
  LayoutDashboardIcon,
  type LucideIcon,
  PiggyBankIcon,
  SettingsIcon,
  TagsIcon,
  TargetIcon,
  UploadIcon,
  WalletIcon,
} from 'lucide-react'

export interface NavItem {
  to: string
  label: string
  icon: LucideIcon
}

/** Shown in the sidebar, and directly in the bottom bar on phones. */
export const primaryNav: NavItem[] = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboardIcon },
  { to: '/transactions', label: 'Transactions', icon: ArrowLeftRightIcon },
  { to: '/budgets', label: 'Budgets', icon: TargetIcon },
]

/** Shown in the sidebar, and under "More" on phones. */
export const secondaryNav: NavItem[] = [
  { to: '/accounts', label: 'Accounts', icon: WalletIcon },
  { to: '/categories', label: 'Categories', icon: TagsIcon },
  { to: '/goals', label: 'Goals', icon: PiggyBankIcon },
  { to: '/import', label: 'Import', icon: UploadIcon },
  { to: '/settings', label: 'Settings', icon: SettingsIcon },
]
