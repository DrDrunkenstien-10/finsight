import type { RouteObject } from 'react-router'
import { AccountsPage } from '@/accounts/AccountsPage'
import { AuthGate } from '@/auth/AuthGate'
import { LoginPage } from '@/auth/LoginPage'
import { SetupPage } from '@/auth/SetupPage'
import { CategoriesPage } from '@/categories/CategoriesPage'
import { DashboardPage } from '@/dashboard/DashboardPage'
import { ImportPage } from '@/import/ImportPage'
import { AddTransactionPage } from '@/transactions/AddTransactionPage'
import { EditTransactionPage } from '@/transactions/EditTransactionPage'
import { TransactionsPage } from '@/transactions/TransactionsPage'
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
              { path: '/', element: <DashboardPage /> },
              { path: '/transactions', element: <TransactionsPage /> },
              { path: '/transactions/new', element: <AddTransactionPage /> },
              { path: '/transactions/:id', element: <EditTransactionPage /> },
              { path: '/accounts', element: <AccountsPage /> },
              { path: '/categories', element: <CategoriesPage /> },
              { path: '/budgets', element: <PlaceholderPage title="Budgets" /> },
              { path: '/goals', element: <PlaceholderPage title="Goals" /> },
              { path: '/import', element: <ImportPage /> },
              { path: '/settings', element: <SettingsPage /> },
              { path: '*', element: <NotFoundPage /> },
            ],
          },
        ],
      },
    ],
  },
]
