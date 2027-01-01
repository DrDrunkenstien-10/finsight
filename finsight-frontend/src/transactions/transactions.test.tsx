import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { toast } from 'sonner'
import { afterEach, expect, test, vi } from 'vitest'
import type { Account } from '@/accounts/accountQueries'
import type { Category } from '@/categories/categoryQueries'
import { todayIso } from '@/lib/date'
import { mockApi, problem, renderApp } from '@/test/app'
import { mockDownloads } from '@/test/downloads'
import type { Transaction } from './transactionQueries'

const signedIn = { setupRequired: false, username: 'asha' }

const account = (id: number, name: string, archived = false): Account => ({
  id,
  name,
  type: 'BANK',
  openingBalance: 0,
  balance: 0,
  archived,
  transactionCount: 0,
})
const accounts = [account(1, 'SBI'), account(2, 'Cash'), account(3, 'Old', true)]

const category = (id: number, name: string, kind: Category['kind']): Category => ({
  id,
  name,
  kind,
  system: false,
  transactionCount: 0,
})
const categories = [category(10, 'Groceries', 'EXPENSE'), category(20, 'Salary', 'INCOME')]

const expense: Transaction = {
  id: 101,
  type: 'EXPENSE',
  date: '2026-12-26',
  amount: 125050,
  account: { id: 1, name: 'SBI' },
  category: { id: 10, name: 'Groceries' },
  description: 'Big Bazaar',
  note: null,
  imported: true,
}
const income: Transaction = {
  ...expense,
  id: 102,
  type: 'INCOME',
  category: { id: 20, name: 'Salary' },
  description: null,
  imported: false,
}
const transfer: Transaction = {
  ...expense,
  id: 103,
  type: 'TRANSFER',
  toAccount: { id: 2, name: 'Cash' },
  category: undefined,
  description: null,
  imported: false,
}

const pageOf = (items: Transaction[], page = 0, totalItems = items.length) =>
  Response.json({ items, page, size: 50, totalItems })

function open(path: string, handlers: Parameters<typeof mockApi>[0] = {}) {
  mockApi({
    'GET /auth/status': () => Response.json(signedIn),
    'GET /accounts': () => Response.json(accounts),
    'GET /categories': () => Response.json(categories),
    'GET /transactions': () => pageOf([expense, income, transfer]),
    ...handlers,
  })
  return renderApp(path, signedIn)
}

const press = (name: string) => userEvent.click(screen.getByRole('button', { name }))
const field = (name: string) => screen.getByLabelText(name)
const chooseType = (name: string) => userEvent.click(screen.getByRole('radio', { name }))
const formLoaded = () => screen.findByLabelText('Amount (₹)')

/** Answers a create request, and records what was sent. */
function createHandler() {
  const sent = vi.fn<(body: unknown) => void>()
  return {
    sent,
    handlers: {
      'POST /transactions': (body: unknown) => {
        sent(body)
        return Response.json(expense, { status: 201 })
      },
    },
  }
}

afterEach(() => {
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
})

test('shows the details and the direction of each transaction', async () => {
  open('/transactions')
  const list = within(await screen.findByRole('list', { name: 'Transactions' }))
  expect(list.getAllByRole('listitem').map((row) => row.textContent)).toEqual([
    'Big Bazaar26/12/2026 · Groceries · SBI · Imported−₹1,250.50',
    'Salary26/12/2026 · SBI+₹1,250.50',
    'Transfer26/12/2026 · SBI → Cash₹1,250.50',
  ])
  expect(screen.getByText('1–3 of 3')).toBeVisible()
  expect(screen.queryByRole('button', { name: 'Next' })).not.toBeInTheDocument()
})

test('filters through the URL, starting again at the first page', async () => {
  const { router } = open('/transactions?page=2', {
    'GET /transactions?page=1': () => pageOf([expense], 1, 51),
    'GET /transactions?type=INCOME': () => pageOf([income]),
    'GET /transactions?type=INCOME&q=pay': () => pageOf([]),
  })
  await screen.findByText('51–51 of 51')
  await press('Filters')
  await userEvent.selectOptions(field('Type'), 'Income')
  expect(await screen.findByText('1–1 of 1')).toBeVisible()
  expect(router.state.location.search).toBe('?type=INCOME')
  expect(screen.getByRole('button', { name: 'Filters (1)' })).toBeVisible()

  await userEvent.type(field('Search'), ' pay ')
  expect(await screen.findByText('No transactions match these filters.')).toBeVisible()
  expect(router.state.location.search).toBe('?type=INCOME&q=pay')

  await press('Clear filters')
  expect(await screen.findByText('1–3 of 3')).toBeVisible()
  expect(router.state.location.search).toBe('')
  expect(field('Search')).toHaveValue('')
})

test('starts with the filters of the URL', async () => {
  open('/transactions?accountId=3&categoryId=10&from=2026-12-01&q=big', {
    'GET /transactions?from=2026-12-01&accountId=3&categoryId=10&q=big': () => pageOf([expense]),
  })
  expect(await screen.findByText('Big Bazaar')).toBeVisible()
  expect(field('From')).toHaveValue('2026-12-01')
  await waitFor(() => expect(field('Account')).toHaveDisplayValue('Old (archived)'))
  await waitFor(() => expect(field('Category')).toHaveDisplayValue('Groceries'))
  expect(field('Search')).toHaveValue('big')
})

test('moves between pages', async () => {
  const fifty = Array.from({ length: 50 }, (_, id) => ({ ...expense, id }))
  const { router } = open('/transactions', {
    'GET /transactions': () => pageOf(fifty, 0, 51),
    'GET /transactions?page=1': () => pageOf([income], 1, 51),
  })
  expect(await screen.findByText('1–50 of 51')).toBeVisible()
  expect(screen.getByRole('button', { name: 'Previous' })).toBeDisabled()
  await press('Next')
  expect(await screen.findByText('51–51 of 51')).toBeVisible()
  expect(router.state.location.search).toBe('?page=2')
  expect(screen.getByRole('button', { name: 'Next' })).toBeDisabled()
  await press('Previous')
  expect(await screen.findByText('1–50 of 51')).toBeVisible()
})

test('goes to the last page when the current one is empty', async () => {
  const { router } = open('/transactions?page=9', {
    'GET /transactions?page=8': () => pageOf([], 8, 51),
    'GET /transactions?page=1': () => pageOf([income], 1, 51),
  })
  expect(await screen.findByText('51–51 of 51')).toBeVisible()
  expect(router.state.location.search).toBe('?page=2')
})

test('a failed load can be retried, and an empty list says what to do', async () => {
  let attempts = 0
  open('/transactions', {
    'GET /transactions': () => (++attempts === 1 ? problem(400, 'Nope') : pageOf([])),
  })
  expect(await screen.findByRole('alert')).toHaveTextContent("Couldn't load your transactions.")
  await press('Try again')
  expect(await screen.findByText(/No transactions yet/)).toBeVisible()
})

test('adds an expense today, and returns to the page before', async () => {
  const { sent, handlers } = createHandler()
  const { router } = open('/accounts', handlers)
  await userEvent.click(screen.getByRole('link', { name: 'Add transaction' }))
  await userEvent.type(await formLoaded(), '1,250.50')
  expect(field('Date')).toHaveValue(todayIso())
  expect(within(field('Account')).queryByText('Old')).not.toBeInTheDocument()
  await userEvent.selectOptions(field('Account'), 'Cash')
  expect(within(field('Category')).queryByText('Salary')).not.toBeInTheDocument()
  await userEvent.selectOptions(field('Category'), 'Groceries')
  await userEvent.type(field('Description (optional)'), ' Veg ')
  await press('Add transaction')
  await waitFor(() => expect(router.state.location.pathname).toBe('/accounts'))
  expect(sent).toHaveBeenCalledExactlyOnceWith({
    type: 'EXPENSE',
    amount: 125050,
    date: todayIso(),
    accountId: 2,
    categoryId: 10,
    description: 'Veg',
    note: '',
  })
  expect({ ...localStorage }).toEqual({ 'finsight-last-account': '2' })
})

test('adds a transfer, without a category', async () => {
  const { sent, handlers } = createHandler()
  const { router } = open('/transactions/new', handlers)
  await userEvent.type(await formLoaded(), '500')
  await chooseType('Transfer')
  expect(screen.queryByLabelText('Category')).not.toBeInTheDocument()
  await userEvent.selectOptions(field('From account'), 'SBI')
  await userEvent.selectOptions(field('To account'), 'SBI')
  await press('Add transaction')
  expect(await screen.findByText('Choose a different account')).toBeVisible()
  expect(sent).not.toHaveBeenCalled()
  await userEvent.selectOptions(field('To account'), 'Cash')
  await press('Add transaction')
  // Opened directly, so there is no page to go back to.
  await waitFor(() => expect(router.state.location.pathname).toBe('/transactions'))
  expect(sent).toHaveBeenCalledExactlyOnceWith({
    type: 'TRANSFER',
    amount: 50000,
    date: todayIso(),
    accountId: 1,
    toAccountId: 2,
    description: '',
    note: '',
  })
})

test('shows every mistake at once', async () => {
  open('/transactions/new')
  await formLoaded()
  await userEvent.clear(field('Date'))
  await press('Add transaction')
  expect(await screen.findByText('Enter an amount such as 1250.50')).toBeVisible()
  expect(screen.getByText('Enter a date')).toBeVisible()
  expect(screen.getAllByText('Choose an account')).toHaveLength(2) // the option and the error
  expect(screen.getAllByText('Choose a category')).toHaveLength(2)
  await userEvent.type(field('Amount (₹)'), '0')
  expect(await screen.findByText('Enter an amount greater than zero')).toBeVisible()
})

test.each([
  ['2', 'Cash'],
  ['3', 'Choose an account'], // archived
  ['99', 'Choose an account'], // deleted
])('with last account %s, starts with "%s"', async (last, shown) => {
  localStorage.setItem('finsight-last-account', last)
  open('/transactions/new')
  await formLoaded()
  expect(field('Account')).toHaveDisplayValue(shown)
})

test('creates a category without leaving the form', async () => {
  const { sent, handlers } = createHandler()
  const list = [...categories]
  open('/transactions/new', {
    ...handlers,
    'GET /categories': () => Response.json(list),
    'POST /categories': (body) => {
      const { name, kind } = body as Category
      if (name === 'Salary') return problem(409, 'This name is already used')
      const created = category(20 + list.length, name, kind)
      list.unshift(created)
      return Response.json(created, { status: 201 })
    },
  })
  await formLoaded()
  await chooseType('Income')
  await userEvent.type(field('Amount (₹)'), '500')
  await userEvent.selectOptions(field('Account'), 'SBI')
  await press('Add transaction')
  await waitFor(() => expect(field('Category')).toBeInvalid())

  await press('New category')
  const dialog = within(await screen.findByRole('dialog', { name: 'Add income category' }))
  await userEvent.type(dialog.getByLabelText('Name'), 'Salary{Enter}')
  expect(await dialog.findByText('This name is already used')).toBeVisible()
  await userEvent.clear(dialog.getByLabelText('Name'))
  await userEvent.type(dialog.getByLabelText('Name'), 'Freelance{Enter}')

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(field('Category')).toHaveDisplayValue('Freelance')
  expect(field('Category')).toBeValid()
  expect(field('Amount (₹)')).toHaveValue('500')
  expect(screen.getAllByRole('option', { name: 'Freelance' })).toHaveLength(1)

  // The form is complete now, and saving a category must not submit it.
  await press('New category')
  await userEvent.type(await screen.findByLabelText('Name'), 'Royalties{Enter}')
  await waitFor(() => expect(field('Category')).toHaveDisplayValue('Royalties'))
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(sent).not.toHaveBeenCalled()

  await press('Add transaction')
  await waitFor(() =>
    expect(sent).toHaveBeenCalledWith(expect.objectContaining({ type: 'INCOME', categoryId: 23 })),
  )
})

test('offers no new category for a transfer', async () => {
  open('/transactions/new')
  await formLoaded()
  expect(screen.getByRole('button', { name: 'New category' })).toBeVisible()
  await chooseType('Transfer')
  expect(screen.queryByRole('button', { name: 'New category' })).not.toBeInTheDocument()
})

test('asks for an account first', async () => {
  open('/transactions/new', { 'GET /accounts': () => Response.json([accounts[2]]) })
  expect(await screen.findByRole('link', { name: 'Go to Accounts' })).toBeVisible()
  expect(screen.queryByLabelText('Amount (₹)')).not.toBeInTheDocument()
})

test('turns an expense into a transfer, and returns to the filtered list', async () => {
  const sent = vi.fn()
  const { router } = open('/transactions?q=big', {
    'GET /transactions?q=big': () => pageOf([expense]),
    'GET /transactions/101': () => Response.json(expense),
    'PUT /transactions/101': (body) => {
      sent(body)
      return Response.json(transfer)
    },
  })
  await userEvent.click(await screen.findByRole('link', { name: /Big Bazaar/ }))
  expect(await formLoaded()).toHaveValue('1250.50')
  expect(field('Category')).toHaveDisplayValue('Groceries')
  await chooseType('Transfer')
  await userEvent.selectOptions(field('To account'), 'Cash')
  await press('Save')
  await waitFor(() => expect(router.state.location.search).toBe('?q=big'))
  expect(sent).toHaveBeenCalledExactlyOnceWith({
    type: 'TRANSFER',
    amount: 125050,
    date: '2026-12-26',
    accountId: 1,
    toAccountId: 2,
    description: 'Big Bazaar',
    note: '',
  })
  expect(localStorage).toHaveLength(0)
})

test('changing the type clears only a category that does not fit', async () => {
  open('/transactions/101', { 'GET /transactions/101': () => Response.json(expense) })
  await formLoaded()
  await chooseType('Transfer')
  await chooseType('Expense')
  expect(field('Category')).toHaveDisplayValue('Groceries')
  await chooseType('Income')
  expect(field('Category')).toHaveDisplayValue('Choose a category')
})

test('an archived account stays available to a transaction that uses it', async () => {
  const old = { ...expense, account: { id: 3, name: 'Old' } }
  open('/transactions/101', { 'GET /transactions/101': () => Response.json(old) })
  await formLoaded()
  expect(field('Account')).toHaveDisplayValue('Old')
})

test('shows errors of the server beside their fields', async () => {
  open('/transactions/101', {
    'GET /transactions/101': () => Response.json(expense),
    'PUT /transactions/101': () =>
      problem(400, 'Validation failed', {
        errors: [{ field: 'accountId', message: 'is archived' }],
      }),
  })
  await formLoaded()
  await press('Save')
  expect(await screen.findByText('Account is archived')).toBeVisible()
})

test('deletes a transaction after confirmation', async () => {
  const remove = vi.fn()
  const { router } = open('/transactions/101', {
    'GET /transactions/101': () => Response.json(expense),
    'DELETE /transactions/101': () => {
      remove()
      return new Response(null, { status: 204 })
    },
  })
  await formLoaded()
  await press('Delete')
  const dialog = await screen.findByRole('alertdialog', { name: 'Delete this transaction?' })
  expect(dialog).toHaveTextContent('₹1,250.50 on 26/12/2026')
  expect(remove).not.toHaveBeenCalled()
  await userEvent.click(within(dialog).getByRole('button', { name: 'Delete' }))
  await waitFor(() => expect(router.state.location.pathname).toBe('/transactions'))
  expect(remove).toHaveBeenCalledOnce()
})

test('says when a transaction does not exist', async () => {
  open('/transactions/999', {
    'GET /transactions/999': () => problem(404, 'This transaction no longer exists'),
  })
  expect(await screen.findByText(/This transaction doesn't exist/)).toBeVisible()
  expect(screen.getByRole('link', { name: 'Go to Transactions' })).toBeVisible()
})

test('exports every match of the current filters as a dated file', async () => {
  const saved = mockDownloads()
  const csv = '\uFEFFDate,Type\r\n2026-12-26,Income\r\n'
  open('/transactions?type=INCOME&q=pay&page=2', {
    'GET /transactions?type=INCOME&q=pay&page=1': () => pageOf([income], 1, 51),
    'GET /transactions/export?type=INCOME&q=pay': () =>
      new Response(csv, { headers: { 'Content-Type': 'text/csv;charset=UTF-8' } }),
  })
  await userEvent.click(await screen.findByRole('button', { name: 'Export CSV' }))
  await waitFor(() => expect(saved).toHaveBeenCalledOnce())
  const [name, file] = saved.mock.calls[0]
  expect(name).toBe(`finsight-transactions-${todayIso()}.csv`)
  // Not text(), which would hide a lost byte order mark.
  expect([...new Uint8Array(await file.arrayBuffer())]).toEqual([...new TextEncoder().encode(csv)])
})

test('says why an export failed', async () => {
  const saved = mockDownloads()
  const error = vi.spyOn(toast, 'error')
  open('/transactions', {
    'GET /transactions/export': () => problem(500, 'Something went wrong'),
  })
  await userEvent.click(await screen.findByRole('button', { name: 'Export CSV' }))
  await waitFor(() => expect(error).toHaveBeenCalledWith('Something went wrong'))
  expect(saved).not.toHaveBeenCalled()
})

test('offers no export without transactions', async () => {
  open('/transactions', { 'GET /transactions': () => pageOf([]) })
  await screen.findByText(/No transactions yet/)
  expect(screen.queryByRole('button', { name: 'Export CSV' })).not.toBeInTheDocument()
})
