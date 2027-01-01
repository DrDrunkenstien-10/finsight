import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, test, vi } from 'vitest'
import { mockApi, problem, renderApp } from '@/test/app'
import type { Preview, PreviewRow } from './importQueries'

const signedIn = { setupRequired: false, username: 'asha' }

const account = (id: number, name: string, archived = false) => ({
  id,
  name,
  type: 'BANK',
  openingBalance: 0,
  balance: 0,
  archived,
  transactionCount: 0,
})
const accounts = [account(1, 'SBI'), account(2, 'BoB'), account(3, 'Old', true)]

const category = (id: number, name: string, kind: string, system = false) => ({
  id,
  name,
  kind,
  system,
  transactionCount: 0,
})
const categories = [
  category(10, 'Groceries', 'EXPENSE'),
  category(20, 'Salary', 'INCOME'),
  category(11, 'Uncategorised', 'EXPENSE', true),
  category(21, 'Uncategorised', 'INCOME', true),
]

const shop: PreviewRow = {
  upiTransactionId: '100000000001',
  date: '2026-11-01',
  type: 'EXPENSE',
  description: 'Corner Store',
  amount: 25050,
  bankAccount: 'Test Bank 1234',
  toBankAccount: null,
  alreadyImported: false,
  possibleDuplicateAccountIds: [],
}
const ravi: PreviewRow = {
  ...shop,
  upiTransactionId: '100000000002',
  type: 'INCOME',
  description: 'Ravi',
}
const self: PreviewRow = {
  ...shop,
  upiTransactionId: '100000000003',
  type: 'TRANSFER',
  description: 'Self transfer',
  toBankAccount: 'Other Bank 5678',
}

const previewOf = (rows: PreviewRow[], extra: Partial<Preview> = {}): Preview => ({
  bankAccounts: [{ name: 'Test Bank 1234', accountId: 1 }],
  rows,
  unreadable: [],
  sent: { stated: null, read: 0 },
  received: { stated: null, read: 0 },
  ...extra,
})
const bothBanks = (first: number | null, second: number | null) => ({
  bankAccounts: [
    { name: 'Test Bank 1234', accountId: first },
    { name: 'Other Bank 5678', accountId: second },
  ],
})

const pdf = new File(['%PDF'], 'statement.pdf', { type: 'application/pdf' })
const press = (name: string) => userEvent.click(screen.getByRole('button', { name }))
const importButton = () => screen.getByRole('button', { name: /^Import \d/ })
const tick = (name: RegExp) => screen.getByRole('checkbox', { name })
const isTicked = (name: RegExp) => tick(name).getAttribute('aria-checked') === 'true'
const isBlocked = (name: RegExp) => tick(name).getAttribute('aria-disabled') === 'true'

function open(
  preview: Preview | (() => Response),
  onImport?: (body: unknown) => Response,
  handlers: Parameters<typeof mockApi>[0] = {},
) {
  const uploaded = vi.fn<(body: unknown) => void>()
  const saved = vi.fn<(body: unknown) => void>()
  const fetchMock = mockApi({
    'GET /auth/status': () => Response.json(signedIn),
    'GET /accounts': () => Response.json(accounts),
    'GET /categories': () => Response.json(categories),
    'POST /imports/gpay/preview': (body) => {
      uploaded(body)
      return typeof preview === 'function' ? preview() : Response.json(preview)
    },
    'POST /imports/gpay': (body) => {
      saved(body)
      const { transactions } = body as { transactions: unknown[] }
      return onImport?.(body) ?? Response.json({ imported: transactions.length })
    },
    ...handlers,
  })
  renderApp('/import', signedIn)
  return { uploaded, saved, fetchMock }
}

async function upload(file = pdf) {
  const input = await screen.findByLabelText('Google Pay statement')
  await userEvent.setup({ applyAccept: false }).upload(input, file)
  await press('Read statement')
}

async function review(...args: Parameters<typeof open>) {
  const result = open(...args)
  await upload()
  await screen.findByRole('heading', { name: 'Review the transactions' })
  return result
}

afterEach(() => {
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
})

test('imports the reviewed rows and shows a summary', async () => {
  const { uploaded, saved, fetchMock } = await review(
    previewOf([shop, ravi, self], {
      ...bothBanks(1, 2),
      unreadable: [{ text: '04 Nov, 2026 Something else', reason: 'No valid amount' }],
    }),
  )
  expect((uploaded.mock.calls[0][0] as FormData).get('file')).toBeInstanceOf(File)
  const uploadCall = fetchMock.mock.calls.find(([url]) => (url as string).endsWith('/preview'))
  expect((uploadCall?.[1]?.headers as Headers).has('Content-Type')).toBe(false)

  const rows = within(screen.getByRole('list', { name: 'Transactions to import' }))
  expect(rows.getByText('01/11/2026 · Expense · SBI')).toBeVisible()
  expect(rows.getByText('01/11/2026 · Transfer · SBI → BoB')).toBeVisible()
  const unreadable = screen.getByRole('list', { name: 'Could not be read' })
  expect(unreadable).toHaveTextContent('04 Nov, 2026 Something elseNo valid amount')

  await userEvent.selectOptions(screen.getByLabelText(/^Category for Corner Store/), 'Groceries')
  await userEvent.click(tick(/Ravi/))
  await press('Import 2 transactions')

  const summary = within(await screen.findByRole('status'))
  expect(summary.getAllByRole('listitem').map((item) => item.textContent)).toEqual([
    'Imported: 2',
    'Skipped: 1',
    'Could not be read: 1',
  ])
  expect(saved).toHaveBeenCalledExactlyOnceWith({
    matches: [
      { bankAccount: 'Test Bank 1234', accountId: 1 },
      { bankAccount: 'Other Bank 5678', accountId: 2 },
    ],
    transactions: [
      {
        upiTransactionId: '100000000001',
        details: {
          type: 'EXPENSE',
          date: '2026-11-01',
          amount: 25050,
          description: 'Corner Store',
          accountId: 1,
          categoryId: 10,
        },
      },
      {
        upiTransactionId: '100000000003',
        details: {
          type: 'TRANSFER',
          date: '2026-11-01',
          amount: 25050,
          description: 'Self transfer',
          accountId: 1,
          toAccountId: 2,
        },
      },
    ],
  })
  await press('Import another statement')
  expect(screen.getByLabelText('Google Pay statement')).toBeVisible()
})

test('rows start as Uncategorised, with categories of their own kind', async () => {
  const { saved } = await review(previewOf([shop, ravi]))
  const select = screen.getByLabelText(/^Category for Ravi/)
  expect(
    within(select)
      .getAllByRole('option')
      .map((option) => option.textContent),
  ).toEqual(['Salary', 'Uncategorised'])
  await userEvent.click(importButton())
  await screen.findByText('Import finished')
  expect(saved.mock.calls[0][0]).toMatchObject({
    transactions: [{ details: { categoryId: 11 } }, { details: { categoryId: 21 } }],
  })
})

test('blocks rows until their bank accounts are matched to different accounts', async () => {
  await review(previewOf([shop, self], bothBanks(null, null)))
  expect(importButton()).toBeDisabled()
  expect(isBlocked(/Corner Store/)).toBe(true)
  expect(within(screen.getByLabelText('Test Bank 1234')).queryByText('Old')).toBeNull()

  await userEvent.selectOptions(screen.getByLabelText('Test Bank 1234'), 'SBI')
  expect(isTicked(/Corner Store/)).toBe(true)
  expect(screen.getByText('Choose an account for Other Bank 5678')).toBeVisible()

  await userEvent.selectOptions(screen.getByLabelText('Other Bank 5678'), 'SBI')
  expect(screen.getByText('Both bank accounts are matched to the same account')).toBeVisible()
  expect(isBlocked(/Self transfer/)).toBe(true)

  await userEvent.selectOptions(screen.getByLabelText('Other Bank 5678'), 'BoB')
  expect(isTicked(/Self transfer/)).toBe(true)
  expect(importButton()).toHaveTextContent('Import 2 transactions')
})

test('leaves out a self transfer without a known destination', async () => {
  await review(previewOf([{ ...self, toBankAccount: null }]))
  expect(isBlocked(/Self transfer/)).toBe(true)
  expect(screen.getByText(/doesn't name the other account/)).toBeVisible()
})

test('never imports a row twice, and skips possible duplicates unless ticked', async () => {
  await review(
    previewOf(
      [
        { ...shop, alreadyImported: true },
        { ...ravi, possibleDuplicateAccountIds: [1] },
      ],
      bothBanks(1, null),
    ),
  )
  expect(isBlocked(/Corner Store/)).toBe(true)
  expect(screen.getByText('Already imported')).toBeVisible()
  expect(isTicked(/Ravi/)).toBe(false)
  expect(screen.getByText('Possible duplicate')).toBeVisible()
  expect(importButton()).toBeDisabled()

  await userEvent.click(tick(/Ravi/))
  expect(importButton()).toHaveTextContent('Import 1 transaction')
  await userEvent.click(tick(/Ravi/))

  // The duplicate is in SBI only.
  await userEvent.selectOptions(screen.getByLabelText('Test Bank 1234'), 'BoB')
  expect(screen.queryByText('Possible duplicate')).not.toBeInTheDocument()
})

test('warns only about totals that differ', async () => {
  await review(
    previewOf([shop], {
      sent: { stated: 30000, read: 25050 },
      received: { stated: 0, read: 0 },
    }),
  )
  expect(screen.getAllByRole('alert')).toHaveLength(1)
  expect(screen.getByRole('alert')).toHaveTextContent(
    'The statement says you sent ₹300.00, but the transactions below add up to ₹250.50.',
  )
})

test('checks the file before uploading it', async () => {
  const { uploaded } = open(previewOf([]))
  await screen.findByLabelText('Google Pay statement')
  await press('Read statement')
  expect(screen.getByText('Choose a file')).toBeVisible()
  await upload(new File(['a'], 'statement.csv', { type: 'text/csv' }))
  expect(screen.getByText('The file must be a PDF')).toBeVisible()
  await upload(new File([new Uint8Array(5 * 1024 * 1024 + 1)], 'big.pdf'))
  expect(screen.getByText('The file must be at most 5 MB')).toBeVisible()
  expect(uploaded).not.toHaveBeenCalled()
})

test("shows why a file can't be read", async () => {
  open(() => problem(422, "This isn't a Google Pay transaction statement."))
  await upload()
  expect(await screen.findByRole('alert')).toHaveTextContent("isn't a Google Pay")
})

test('keeps the choices if saving fails', async () => {
  const answers = [
    problem(400, 'Validation failed', { errors: [] }),
    problem(409, 'Some of these payments are already imported.'),
  ]
  await review(previewOf([shop, ravi]), () => answers.shift()!)
  await userEvent.click(tick(/Ravi/))
  await userEvent.click(importButton())
  expect(await screen.findByRole('alert')).toHaveTextContent('An account or category has changed')
  expect(isTicked(/Ravi/)).toBe(false)
  await userEvent.click(importButton())
  await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('already imported'))
})

test('creates a category for a row while reviewing', async () => {
  const list = [...categories]
  const { saved } = await review(previewOf([shop, ravi, self], bothBanks(1, 2)), undefined, {
    'GET /categories': () => Response.json(list),
    'POST /categories': (body) => {
      const { name, kind } = body as { name: string; kind: string }
      if (name === 'Salary') return problem(409, 'This name is already used')
      const created = category(30 + list.length, name, kind)
      list.unshift(created)
      return Response.json(created, { status: 201 })
    },
  })
  expect(screen.queryByRole('button', { name: /^New category for Self/ })).not.toBeInTheDocument()
  await userEvent.selectOptions(screen.getByLabelText(/^Category for Corner Store/), 'Groceries')

  await userEvent.click(screen.getByRole('button', { name: /^New category for Ravi/ }))
  const dialog = within(await screen.findByRole('dialog', { name: 'Add income category' }))
  await userEvent.type(dialog.getByLabelText('Name'), 'Salary{Enter}')
  expect(await dialog.findByText('This name is already used')).toBeVisible()
  await userEvent.clear(dialog.getByLabelText('Name'))
  await userEvent.type(dialog.getByLabelText('Name'), 'Gifts{Enter}')
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())

  expect(screen.getByLabelText(/^Category for Ravi/)).toHaveDisplayValue('Gifts')
  expect(screen.getByLabelText(/^Category for Corner Store/)).toHaveDisplayValue('Groceries')
  expect(screen.getAllByRole('option', { name: 'Gifts' })).toHaveLength(1)
  expect(saved).not.toHaveBeenCalled()

  await userEvent.click(importButton())
  await waitFor(() => expect(saved).toHaveBeenCalledOnce())
  const { transactions } = saved.mock.calls[0][0] as {
    transactions: { details: { categoryId?: number } }[]
  }
  expect(transactions.map(({ details }) => details.categoryId)).toEqual([10, 34, undefined])
})

test('needs an active account', async () => {
  mockApi({
    'GET /auth/status': () => Response.json(signedIn),
    'GET /accounts': () => Response.json([account(3, 'Old', true)]),
    'GET /categories': () => Response.json(categories),
  })
  renderApp('/import', signedIn)
  expect(await screen.findByText(/You need an account first/)).toBeVisible()
})
