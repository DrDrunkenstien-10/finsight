import type { RouteObject } from 'react-router'
import { AppLayout } from './AppLayout'
import { ErrorPage } from './ErrorPage'
import { NotFoundPage } from './NotFoundPage'
import { PlaceholderPage } from './PlaceholderPage'

export const routes: RouteObject[] = [
  {
    element: <AppLayout />,
    errorElement: <ErrorPage />,
    children: [
      { path: '/', element: <PlaceholderPage title="Dashboard" /> },
      { path: '/transactions', element: <PlaceholderPage title="Transactions" /> },
      { path: '/transactions/new', element: <PlaceholderPage title="Add transaction" /> },
      { path: '/accounts', element: <PlaceholderPage title="Accounts" /> },
      { path: '/categories', element: <PlaceholderPage title="Categories" /> },
      { path: '/budgets', element: <PlaceholderPage title="Budgets" /> },
      { path: '/goals', element: <PlaceholderPage title="Goals" /> },
      { path: '/import', element: <PlaceholderPage title="Import" /> },
      { path: '/settings', element: <PlaceholderPage title="Settings" /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]
