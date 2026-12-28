import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { toast } from 'sonner'
import { afterEach, expect, test, vi } from 'vitest'
import { mockApi, problem, renderApp } from '@/test/app'
import type { Account } from './accountQueries'

const signedIn = { setupRequired: false, username: 'asha' }

const account = (id: number, name: string, extra: Partial<Account> = {}): Account => ({
  id,
  name,
  type: 'BANK',
  openingBalance: 0,
  balance: 0,
  archived: false,
  transactionCount: 0,
  ...extra,
})

const cash = account(1, 'Cash', { type: 'CASH', openingBalance: -5050, balance: -5050 })
const sbi = account(2, 'SBI', { balance: 11550000, transactionCount: 3 })
const spent = account(3, 'Spent', { transactionCount: 2 })
const old = account(4, 'Old', { balance: 70000, archived: true, transactionCount: 1 })

/** Shows the page with a backend whose list can change. */
async function open(handlers: Parameters<typeof mockApi>[0] = {}) {
  const server = { accounts: [cash, sbi, spent, old] }
  mockApi({
    'GET /auth/status': () => Response.json(signedIn),
    'GET /accounts': () => Response.json(server.accounts),
    ...handlers,
  })
  renderApp('/accounts', signedIn)
  await screen.findByRole('list', { name: 'Active accounts' })
  return server
}

const list = (name: string) => within(screen.getByRole('list', { name }))
const button = (name: string) => screen.queryByRole('button', { name })
const press = (name: string) => userEvent.click(screen.getByRole('button', { name }))
const balanceField = () => screen.getByLabelText('Opening balance (₹)')
const dialogClosed = (role = 'dialog') =>
  waitFor(() => expect(screen.queryByRole(role)).not.toBeInTheDocument())
const headingFocused = () =>
  waitFor(() => expect(screen.getByRole('heading', { level: 1 })).toHaveFocus())

afterEach(() => {
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
})

test('shows balances, and a total without the archived accounts', async () => {
  await open()
  const active = list('Active accounts')
  expect(active.getAllByRole('listitem')).toHaveLength(3)
  expect(active.getByText('-₹50.50')).toBeVisible()
  expect(active.getByText('₹1,15,500.00')).toBeVisible()
  expect(list('Archived accounts').getByText('₹700.00')).toBeVisible()
  expect(screen.getByText('Total balance').nextSibling).toHaveTextContent('₹1,15,449.50')
})

test('offers Delete without transactions and Archive with them', async () => {
  await open()
  expect(button('Delete Cash')).toBeVisible()
  expect(button('Archive Cash')).not.toBeInTheDocument()
  expect(button('Archive SBI')).toBeVisible()
  expect(button('Delete SBI')).not.toBeInTheDocument()
  expect(button('Restore Old')).toBeVisible()
  expect(button('Archive Old')).not.toBeInTheDocument()
  expect(button('Delete Old')).not.toBeInTheDocument()
})

test('adds an account with its opening balance in paise', async () => {
  const create = vi.fn()
  const server = await open({
    'POST /accounts': (body) => {
      create(body)
      const added = account(5, 'Wallet', { type: 'CASH', balance: -125050 })
      server.accounts = [...server.accounts, added]
      return Response.json(added, { status: 201 })
    },
  })
  await press('Add account')
  await userEvent.type(await screen.findByLabelText('Name'), ' Wallet ')
  await userEvent.selectOptions(screen.getByLabelText('Type'), 'Cash')
  await userEvent.clear(balanceField())
  await userEvent.type(balanceField(), '-1,250.50{Enter}')
  await dialogClosed()
  expect(create).toHaveBeenCalledExactlyOnceWith({
    name: 'Wallet',
    type: 'CASH',
    openingBalance: -125050,
  })
  expect(await screen.findByText('Wallet')).toBeVisible()
})

test('sends nothing without a name and a valid amount', async () => {
  await open()
  await press('Add account')
  await screen.findByRole('dialog')
  await userEvent.clear(balanceField())
  await userEvent.type(balanceField(), '12.345{Enter}')
  expect(await screen.findByText('Enter a name')).toBeVisible()
  expect(screen.getByText('Enter an amount such as 1250.50')).toBeVisible()

  await userEvent.clear(balanceField())
  await userEvent.type(balanceField(), '1000000000000.01')
  expect(await screen.findByText('Use at most ₹1 lakh crore')).toBeVisible()
})

test('edits an account, starting from its current details', async () => {
  const update = vi.fn()
  const server = await open({
    'PUT /accounts/1': (body) => {
      update(body)
      server.accounts = [{ ...cash, name: 'Purse' }, sbi, spent, old]
      return Response.json(server.accounts[0])
    },
  })
  await press('Edit Cash')
  const name = await screen.findByLabelText('Name')
  expect(name).toHaveValue('Cash')
  expect(screen.getByLabelText('Type')).toHaveValue('CASH')
  expect(balanceField()).toHaveValue('-50.50')
  await userEvent.clear(name)
  await userEvent.type(name, 'Purse{Enter}')
  await dialogClosed()
  expect(update).toHaveBeenCalledExactlyOnceWith({
    name: 'Purse',
    type: 'CASH',
    openingBalance: -5050,
  })
  expect(await screen.findByText('Purse')).toBeVisible()
})

test('shows a duplicate name beside the field', async () => {
  await open({
    'POST /accounts': () =>
      problem(400, 'Validation failed', {
        errors: [{ field: 'name', message: 'is already used' }],
      }),
  })
  await press('Add account')
  await userEvent.type(await screen.findByLabelText('Name'), 'sbi{Enter}')
  expect(await screen.findByText('Name is already used')).toBeVisible()
})

test('warns before archiving an account that holds money', async () => {
  const archive = vi.fn()
  const server = await open({
    'POST /accounts/2/archive': () => {
      archive()
      server.accounts = [cash, spent, old, { ...sbi, archived: true }]
      return Response.json(server.accounts[3])
    },
  })
  await press('Archive SBI')
  const dialog = await screen.findByRole('alertdialog', { name: 'Archive “SBI”?' })
  expect(dialog).toHaveTextContent('₹1,15,500.00')
  expect(archive).not.toHaveBeenCalled()
  await press('Archive')
  await dialogClosed('alertdialog')
  expect(archive).toHaveBeenCalledOnce()
  expect(await list('Archived accounts').findByText('SBI')).toBeVisible()
  await headingFocused()
})

test('archives an empty account without asking', async () => {
  const server = await open({
    'POST /accounts/3/archive': () => {
      server.accounts = [cash, sbi, old, { ...spent, archived: true }]
      return Response.json(server.accounts[3])
    },
  })
  await press('Archive Spent')
  expect(await list('Archived accounts').findByText('Spent')).toBeVisible()
  await headingFocused()
})

test('restores an archived account', async () => {
  const server = await open({
    'POST /accounts/4/restore': () => {
      server.accounts = [cash, { ...old, archived: false }, sbi, spent]
      return Response.json(server.accounts[1])
    },
  })
  await press('Restore Old')
  expect(await list('Active accounts').findByText('Old')).toBeVisible()
  expect(screen.queryByRole('heading', { name: 'Archived' })).not.toBeInTheDocument()
  await headingFocused()
})

test('says why an account could not be restored', async () => {
  const toastError = vi.spyOn(toast, 'error')
  await open({ 'POST /accounts/4/restore': () => problem(500, 'Something went wrong') })
  await press('Restore Old')
  await waitFor(() => expect(toastError).toHaveBeenCalledWith('Something went wrong'))
  expect(list('Archived accounts').getByText('Old')).toBeVisible()
})

test('deletes an unused account after confirmation', async () => {
  const remove = vi.fn()
  const server = await open({
    'DELETE /accounts/1': () => {
      remove()
      server.accounts = [sbi, spent, old]
      return new Response(null, { status: 204 })
    },
  })
  await press('Delete Cash')
  await screen.findByRole('alertdialog', { name: 'Delete “Cash”?' })
  expect(remove).not.toHaveBeenCalled()
  await press('Delete')
  await waitFor(() => expect(button('Edit Cash')).not.toBeInTheDocument())
  expect(remove).toHaveBeenCalledOnce()
  await headingFocused()
})

test('offers Archive when transactions were added in the meantime', async () => {
  const toastError = vi.spyOn(toast, 'error')
  const server = await open({
    'DELETE /accounts/1': () => {
      server.accounts = [{ ...cash, transactionCount: 1 }, sbi, spent, old]
      return problem(409, 'This account has transactions. Archive it instead.')
    },
  })
  await press('Delete Cash')
  await screen.findByRole('alertdialog')
  await press('Delete')
  await dialogClosed('alertdialog')
  expect(toastError).toHaveBeenCalledWith('This account has transactions. Archive it instead.')
  expect(button('Archive Cash')).toBeVisible()
})

test('a failed load can be retried, and an empty list says what to do', async () => {
  let attempts = 0
  mockApi({
    'GET /auth/status': () => Response.json(signedIn),
    'GET /accounts': () =>
      ++attempts === 1 ? problem(400, 'Something went wrong') : Response.json([]),
  })
  renderApp('/accounts', signedIn)
  expect(await screen.findByRole('alert')).toHaveTextContent("Couldn't load your accounts.")
  await press('Try again')
  expect(await screen.findByText(/No accounts yet/)).toBeVisible()
  expect(button('Add account')).toBeVisible()
})
