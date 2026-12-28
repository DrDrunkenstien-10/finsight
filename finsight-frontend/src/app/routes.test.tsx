import { act, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { mockApi, renderApp } from '@/test/app'
import { routes } from './routes'

const signedIn = { setupRequired: false, username: 'asha' }
const renderAt = (path: string) => renderApp(path, signedIn)

beforeEach(
  () =>
    void mockApi({
      'GET /auth/status': () => Response.json(signedIn),
      'GET /accounts': () => Response.json([]),
      'GET /categories': () => Response.json([]),
      'GET /transactions': () => Response.json({ items: [], page: 0, size: 50, totalItems: 0 }),
    }),
)

const heading = (name: string) => screen.findByRole('heading', { level: 1, name })

afterEach(() => {
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
})

test.each([
  ['/', 'Dashboard'],
  ['/transactions', 'Transactions'],
  ['/transactions/new', 'Add transaction'],
  ['/accounts', 'Accounts'],
  ['/categories', 'Categories'],
  ['/budgets', 'Budgets'],
  ['/goals', 'Goals'],
  ['/import', 'Import'],
  ['/settings', 'Settings'],
  ['/nope', 'Page not found'],
])('%s shows "%s"', async (path, title) => {
  renderAt(path)
  expect(await heading(title)).toBeVisible()
})

test('marks only the current section in the sidebar', () => {
  renderAt('/budgets')
  const sidebar = within(screen.getByRole('navigation', { name: 'Sidebar' }))
  const current = sidebar
    .getAllByRole('link')
    .filter((link) => link.getAttribute('aria-current') === 'page')
  expect(current.map((link) => link.textContent)).toEqual(['Budgets'])
})

test('Add transaction is one click away', async () => {
  renderAt('/goals')
  await userEvent.click(screen.getByRole('link', { name: 'Add transaction' }))
  expect(await heading('Add transaction')).toBeVisible()
})

test('the More menu works by keyboard and closes after navigating', async () => {
  const user = userEvent.setup()
  renderAt('/')
  screen.getByRole('button', { name: 'More' }).focus()
  await user.keyboard('{Enter}')

  const dialog = await screen.findByRole('dialog', { name: 'More' })
  const accounts = within(dialog).getByRole('link', { name: 'Accounts' })
  for (let i = 0; i < 8 && document.activeElement !== accounts; i++) await user.tab()
  expect(accounts).toHaveFocus()
  await user.keyboard('{Enter}')

  expect(await heading('Accounts')).toBeInTheDocument()
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
})

test('switches theme and remembers the choice', async () => {
  const user = userEvent.setup()
  renderAt('/')
  for (const [name, dark] of [
    ['Dark', true],
    ['Light', false],
  ] as const) {
    await user.click(screen.getByRole('button', { name: 'Theme' }))
    await user.click(await screen.findByRole('menuitemradio', { name }))
    expect(document.documentElement.classList.contains('dark')).toBe(dark)
    expect(localStorage.getItem('finsight-theme')).toBe(name.toLowerCase())
    await user.keyboard('{Escape}')
    await waitFor(() => expect(screen.queryByRole('menu')).not.toBeInTheDocument())
  }
})

test('replaces the page while offline and restores it afterwards', async () => {
  const onLine = vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(true)
  // A page that loads nothing, because loading shows a status too.
  renderAt('/budgets')
  const title = await heading('Budgets')

  onLine.mockReturnValue(false)
  act(() => void window.dispatchEvent(new Event('offline')))
  expect(screen.getByRole('status')).toHaveTextContent("You're offline")
  expect(title).not.toBeVisible()

  onLine.mockReturnValue(true)
  act(() => void window.dispatchEvent(new Event('online')))
  expect(screen.queryByRole('status')).not.toBeInTheDocument()
  expect(title).toBeVisible()
})

test('shows the error page when a page crashes', async () => {
  vi.spyOn(console, 'error').mockImplementation(() => {})
  const Crash = () => {
    throw new Error('boom')
  }
  const crashing = [{ ...routes[0], children: [{ path: '/', element: <Crash /> }] }]
  render(<RouterProvider router={createMemoryRouter(crashing as typeof routes)} />)
  expect(await heading('Something went wrong')).toBeVisible()
})
