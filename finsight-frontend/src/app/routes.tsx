import type { RouteObject } from 'react-router'
import { AccountsPage } from '@/accounts/AccountsPage'
import { AuthGate } from '@/auth/AuthGate'
import { LoginPage } from '@/auth/LoginPage'
import { SetupPage } from '@/auth/SetupPage'
import { CategoriesPage } from '@/categories/CategoriesPage'
import { AppLayout } from './AppLayout'
import { ErrorPage } from './ErrorPage'
import { NotFoundPage } from './NotFoundPage'
import { PlaceholderPage } from './PlaceholderPage'
import { SettingsPage } from './SettingsPage'

export const routes: RouteObject[] = [
  {
    errorElement: <ErrorPage />,
    children: [
      {
        element: <AuthGate screen="setup" />,
        children: [{ path: '/setup', element: <SetupPage /> }],
      },
      {
        element: <AuthGate screen="login" />,
        children: [{ path: '/login', element: <LoginPage /> }],
      },
      {
        element: <AuthGate screen="app" />,
        children: [
          {
            element: <AppLayout />,
            children: [
              { path: '/', element: <PlaceholderPage title="Dashboard" /> },
              { path: '/transactions', element: <PlaceholderPage title="Transactions" /> },
              { path: '/transactions/new', element: <PlaceholderPage title="Add transaction" /> },
              { path: '/accounts', element: <AccountsPage /> },
              { path: '/categories', element: <CategoriesPage /> },
              { path: '/budgets', element: <PlaceholderPage title="Budgets" /> },
              { path: '/goals', element: <PlaceholderPage title="Goals" /> },
              { path: '/import', element: <PlaceholderPage title="Import" /> },
              { path: '/settings', element: <SettingsPage /> },
              { path: '*', element: <NotFoundPage /> },
            ],
          },
        ],
      },
    ],
  },
]
