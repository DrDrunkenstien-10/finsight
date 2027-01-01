import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { mockApi, problem, renderApp } from '@/test/app'
import type { MonthlyTotals, Summary } from './dashboardQueries'

const signedIn = { setupRequired: false, username: 'asha' }

const summary: Omit<Summary, 'range'> = {
  netWorth: 11550000,
  income: 1000000,
  expenses: 250000,
  savingsRate: 75,
  spendingByCategory: [
    { categoryId: 10, name: 'Rent', amount: 200000 },
    { categoryId: 11, name: 'Fuel', amount: 49000 },
    { categoryId: 12, name: 'DTH', amount: 1000 },
  ],
}
const account = {
  id: 1,
  name: 'SBI',
  type: 'BANK',
  openingBalance: 0,
  balance: 0,
  archived: false,
  transactionCount: 0,
}
const nothing = { netWorth: 0, income: 0, expenses: 0, savingsRate: null, spendingByCategory: [] }

const totals: MonthlyTotals[] = Array.from({ length: 12 }, (_, index) => ({
  month: `2026-${String(index + 1).padStart(2, '0')}`,
  income: index === 11 ? 1000000 : 0,
  expenses: index === 11 ? 250000 : 0,
}))

const recent = {
  id: 101,
  type: 'EXPENSE',
  date: '2026-12-26',
  amount: 125050,
  account: { id: 1, name: 'SBI' },
  category: { id: 11, name: 'Fuel' },
  description: 'Petrol',
  note: null,
  imported: false,
}
const page = (items: unknown[]) =>
  Response.json({ items, page: 0, size: 5, totalItems: items.length })

const summaryOf = (from: string, to: string) => `GET /dashboard/summary?from=${from}&to=${to}`
const DECEMBER = summaryOf('2026-12-01', '2026-12-31')

function open(path = '/', handlers: Parameters<typeof mockApi>[0] = {}) {
  const fetchMock = mockApi({
    'GET /auth/status': () => Response.json(signedIn),
    'GET /accounts': () => Response.json([account]),
    'GET /categories': () => Response.json([]),
    [DECEMBER]: () => Response.json(summary),
    'GET /dashboard/monthly-totals': () => Response.json(totals),
    'GET /transactions?size=5': () => page([recent]),
    ...handlers,
  })
  return { fetchMock, ...renderApp(path, signedIn) }
}

const figure = async (label: string) =>
  (await screen.findByText(label, { selector: 'dt' })).nextElementSibling
const field = (name: string) => screen.getByLabelText(name)
const choosePeriod = (name: string) => userEvent.selectOptions(field('Period'), name)
const categoryLinks = async () =>
  within(await screen.findByRole('list', { name: 'Spending by category' })).getAllByRole('link')

beforeEach(() => {
  // Only the date, so that waiting still works.
  vi.useFakeTimers({ toFake: ['Date'], now: new Date('2026-12-28T12:00:00') })
})
afterEach(() => {
  vi.useRealTimers()
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
})

test('summarises this month', async () => {
  open()
  expect(await figure('Net worth')).toHaveTextContent('₹1,15,500.00')
  expect(await figure('Income')).toHaveTextContent('₹10,000.00')
  expect(await figure('Expenses')).toHaveTextContent('₹2,500.00')
  expect(await figure('Savings rate')).toHaveTextContent('75%')
  expect(screen.getByText('01/12/2026 – 31/12/2026')).toBeVisible()
  const list = await screen.findByRole('list', { name: 'Recent transactions' })
  expect(within(list).getByRole('link')).toHaveTextContent(
    'Petrol26/12/2026 · Fuel · SBI−₹1,250.50',
  )
})

test('lists the spending of each category with a link to its transactions', async () => {
  open()
  const links = await categoryLinks()
  expect(links.map((link) => link.textContent)).toEqual([
    'Rent₹2,000.00 80%',
    'Fuel₹490.00 20%',
    'DTH₹10.00 <1%',
  ])
  expect(links[0]).toHaveAttribute(
    'href',
    '/transactions?categoryId=10&from=2026-12-01&to=2026-12-31',
  )
  expect(screen.queryByRole('button', { name: /^Show all/ })).not.toBeInTheDocument()
})

test('shows the smaller categories on request', async () => {
  const spendingByCategory = Array.from({ length: 9 }, (_, index) => ({
    categoryId: index,
    name: `Category ${index}`,
    amount: 1000 - index,
  }))
  open('/', { [DECEMBER]: () => Response.json({ ...summary, spendingByCategory }) })
  expect(await categoryLinks()).toHaveLength(8)
  await userEvent.click(screen.getByRole('button', { name: 'Show all 9' }))
  expect(await categoryLinks()).toHaveLength(9)
  await userEvent.click(screen.getByRole('button', { name: 'Show fewer' }))
  expect(await categoryLinks()).toHaveLength(8)
})

test('changes the period through the URL', async () => {
  const other = (income: number) => () => Response.json({ ...summary, income })
  const { router } = open('/', {
    [summaryOf('2026-11-01', '2026-11-30')]: other(100),
    [summaryOf('2025-11-01', '2025-11-30')]: other(200),
    [summaryOf('2026-04-01', '2027-03-31')]: other(300),
  })
  const search = () => router.state.location.search

  await screen.findByLabelText('Period')
  await choosePeriod('Last month')
  await waitFor(async () => expect(await figure('Income')).toHaveTextContent('₹1.00'))
  expect(search()).toBe('?period=last-month')

  await choosePeriod('Choose a month')
  expect(field('Month')).toHaveDisplayValue('November')
  await userEvent.selectOptions(field('Year'), '2025')
  await waitFor(async () => expect(await figure('Income')).toHaveTextContent('₹2.00'))
  expect(search()).toBe('?period=month&month=2025-11')

  await choosePeriod('This financial year')
  await waitFor(async () => expect(await figure('Income')).toHaveTextContent('₹3.00'))

  await choosePeriod('This month')
  await waitFor(async () => expect(await figure('Income')).toHaveTextContent('₹10,000.00'))
  expect(search()).toBe('')
})

test('requests a custom range only when it is valid', async () => {
  const { fetchMock } = open('/', {
    [summaryOf('2026-12-01', '2026-12-10')]: () => Response.json({ ...summary, income: 100 }),
  })
  await figure('Income')
  await choosePeriod('Custom range')
  expect(field('From')).toHaveValue('2026-12-01')
  const requests = fetchMock.mock.calls.length

  fireEvent.change(field('To'), { target: { value: '2026-11-30' } })
  expect(await screen.findByText('Must not be before the start date')).toBeVisible()
  fireEvent.change(field('To'), { target: { value: '' } })
  expect(await screen.findByText('Choose both dates to see this period.')).toBeVisible()
  expect(fetchMock).toHaveBeenCalledTimes(requests)

  fireEvent.change(field('To'), { target: { value: '2026-12-10' } })
  await waitFor(async () => expect(await figure('Income')).toHaveTextContent('₹1.00'))
})

test('shows the monthly totals as a table too', async () => {
  open()
  await userEvent.click(await screen.findByText('Show as table'))
  const rows = within(screen.getByRole('table')).getAllByRole('row')
  expect(rows).toHaveLength(13)
  expect(rows[1]).toHaveTextContent('Jan 2026₹0.00₹0.00')
  expect(rows[12]).toHaveTextContent('Dec 2026₹10,000.00₹2,500.00')
})

test('welcomes a new user until the first account is added', async () => {
  const accounts: unknown[] = []
  open('/', {
    [DECEMBER]: () => Response.json(nothing),
    'GET /transactions?size=5': () => page([]),
    'GET /accounts': () => Response.json(accounts),
    'POST /accounts': () => {
      accounts.push(account)
      return Response.json(account, { status: 201 })
    },
  })
  expect(await screen.findByRole('heading', { name: 'Welcome to Finsight' })).toBeVisible()
  expect(screen.queryByText('Net worth')).not.toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Restore a backup' })).toHaveAttribute(
    'href',
    '/settings',
  )

  await userEvent.click(screen.getByRole('button', { name: 'Add your first account' }))
  await userEvent.type(await screen.findByLabelText('Name'), 'SBI{Enter}')

  expect(await figure('Net worth')).toBeVisible()
  expect(screen.queryByText('Welcome to Finsight')).not.toBeInTheDocument()
  await waitFor(() => expect(screen.getByRole('heading', { name: 'Dashboard' })).toHaveFocus())
  expect(await screen.findByRole('link', { name: 'Add your first transaction' })).toBeVisible()
})

test('shows the figures if the accounts fail to load', async () => {
  open('/', { 'GET /accounts': () => problem(500, 'Something went wrong') })
  expect(await figure('Net worth')).toHaveTextContent('₹1,15,500.00')
})

test('suggests next steps only until there is a transaction', async () => {
  open()
  expect(await screen.findByRole('list', { name: 'Recent transactions' })).toBeVisible()
  expect(screen.queryByText('Next, add your transactions')).not.toBeInTheDocument()
})

test('explains what is missing on a new install', async () => {
  open('/', {
    [DECEMBER]: () => Response.json(nothing),
    'GET /dashboard/monthly-totals': () =>
      Response.json(totals.map((month) => ({ ...month, income: 0, expenses: 0 }))),
    'GET /transactions?size=5': () => page([]),
  })
  expect(await figure('Savings rate')).toHaveTextContent('—')
  expect(screen.getByText('No spending in this period.')).toBeVisible()
  expect(await screen.findByText('No income or expenses in the last 12 months.')).toBeVisible()
  expect(await screen.findByText('No transactions yet.')).toBeVisible()
  expect(screen.getByRole('link', { name: 'Import a Google Pay statement' })).toHaveAttribute(
    'href',
    '/import',
  )
})

test('a section that fails to load can be retried on its own', async () => {
  let failing = true
  open('/', {
    [DECEMBER]: () => (failing ? problem(400, 'Nope') : Response.json(summary)),
  })
  expect(await screen.findByText("Couldn't load your summary.")).toBeVisible()
  expect(await screen.findByRole('list', { name: 'Recent transactions' })).toBeVisible()
  failing = false
  await userEvent.click(screen.getByRole('button', { name: 'Try again' }))
  expect(await figure('Income')).toHaveTextContent('₹10,000.00')
})
