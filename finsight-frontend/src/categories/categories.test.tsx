import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, test, vi } from 'vitest'
import { mockApi, problem, renderApp } from '@/test/app'
import type { Category } from './categoryQueries'

const signedIn = { setupRequired: false, username: 'asha' }

const category = (id: number, name: string, extra: Partial<Category> = {}): Category => ({
  id,
  name,
  kind: 'EXPENSE',
  system: false,
  transactionCount: 0,
  ...extra,
})

const fuel = category(1, 'Fuel')
const rent = category(2, 'Rent', { transactionCount: 2 })
const salary = category(3, 'Salary', { kind: 'INCOME', transactionCount: 1 })
const uncategorised = category(4, 'Uncategorised', { system: true })

/** Shows the page with a backend whose list can change. */
async function open(handlers: Parameters<typeof mockApi>[0] = {}) {
  const server = { categories: [fuel, rent, salary, uncategorised] }
  const fetchMock = mockApi({
    'GET /auth/status': () => Response.json(signedIn),
    'GET /categories': () => Response.json(server.categories),
    ...handlers,
  })
  renderApp('/categories', signedIn)
  await screen.findByRole('list', { name: 'Expense categories' })
  return { server, fetchMock }
}

const list = (name: string) => within(screen.getByRole('list', { name }))
const press = (name: string) => userEvent.click(screen.getByRole('button', { name }))
const dialogClosed = (role = 'dialog') =>
  waitFor(() => expect(screen.queryByRole(role)).not.toBeInTheDocument())

afterEach(() => {
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
})

test('shows both kinds, and no actions for Uncategorised', async () => {
  await open()
  expect(list('Income categories').getAllByRole('listitem')).toHaveLength(1)
  expect(list('Income categories').getByText('1 transaction')).toBeVisible()
  const expenses = list('Expense categories').getAllByRole('listitem')
  expect(expenses).toHaveLength(3)
  expect(within(expenses[1]).getByText('2 transactions')).toBeVisible()
  expect(within(expenses[1]).getAllByRole('button')).toHaveLength(2)
  expect(within(expenses[2]).queryByRole('button')).not.toBeInTheDocument()
})

test('adds a category of the right kind', async () => {
  const create = vi.fn()
  const { server } = await open({
    'POST /categories': (body) => {
      create(body)
      const added = category(5, 'Bonus', { kind: 'INCOME' })
      server.categories = [...server.categories, added]
      return Response.json(added, { status: 201 })
    },
  })
  await press('Add income category')
  await userEvent.type(await screen.findByLabelText('Name'), ' Bonus {Enter}')
  await dialogClosed()
  expect(create).toHaveBeenCalledExactlyOnceWith({ name: 'Bonus', kind: 'INCOME' })
  expect(await list('Income categories').findByText('Bonus')).toBeVisible()
})

test('asks for a name and sends nothing without one', async () => {
  await open()
  await press('Add expense category')
  await userEvent.type(await screen.findByLabelText('Name'), '  {Enter}')
  expect(await screen.findByText('Enter a name')).toBeVisible()
  expect(screen.getByLabelText('Name')).toBeInvalid()
})

test('renames a category, starting from its current name', async () => {
  const rename = vi.fn()
  const { server } = await open({
    'PUT /categories/1': (body) => {
      rename(body)
      server.categories = [category(1, 'Petrol'), rent, salary, uncategorised]
      return Response.json(server.categories[0])
    },
  })
  await press('Rename Fuel')
  const name = await screen.findByLabelText('Name')
  expect(name).toHaveValue('Fuel')
  await userEvent.clear(name)
  await userEvent.type(name, 'Petrol{Enter}')
  await dialogClosed()
  expect(rename).toHaveBeenCalledExactlyOnceWith({ name: 'Petrol' })
  expect(await screen.findByText('Petrol')).toBeVisible()
})

test('shows a duplicate name beside the field', async () => {
  await open({
    'POST /categories': () =>
      problem(400, 'Validation failed', {
        errors: [{ field: 'name', message: 'is already used' }],
      }),
  })
  await press('Add expense category')
  await userEvent.type(await screen.findByLabelText('Name'), 'fuel{Enter}')
  expect(await screen.findByText('Name is already used')).toBeVisible()
  expect(screen.getByLabelText('Name')).toHaveValue('fuel')
})

test('deletes an unused category after confirmation', async () => {
  const remove = vi.fn()
  const { server } = await open({
    'DELETE /categories/1': () => {
      remove()
      server.categories = [rent, salary, uncategorised]
      return new Response(null, { status: 204 })
    },
  })
  await press('Delete Fuel')
  await screen.findByRole('alertdialog', { name: 'Delete “Fuel”?' })
  expect(screen.queryByLabelText('Move transactions to')).not.toBeInTheDocument()
  await press('Cancel')
  await dialogClosed('alertdialog')
  expect(remove).not.toHaveBeenCalled()

  await press('Delete Fuel')
  await screen.findByRole('alertdialog')
  await press('Delete')
  await waitFor(() => expect(screen.queryByText('Fuel')).not.toBeInTheDocument())
  expect(remove).toHaveBeenCalledOnce()
  await waitFor(() => expect(screen.getByRole('heading', { name: 'Expense' })).toHaveFocus())
})

test('a category in use needs another one of the same kind for its transactions', async () => {
  const remove = vi.fn()
  await open({
    'DELETE /categories/2?moveTo=1': () => {
      remove()
      return new Response(null, { status: 204 })
    },
  })
  await press('Delete Rent')
  const select = await screen.findByLabelText('Move transactions to')
  expect(select).toHaveValue('')
  expect(
    within(select)
      .getAllByRole('option')
      .map((option) => option.textContent),
  ).toEqual(['Choose a category', 'Fuel', 'Uncategorised'])

  await press('Move and delete')
  expect(await screen.findByText('Choose a category', { selector: '[role=alert]' })).toBeVisible()
  expect(remove).not.toHaveBeenCalled()

  await userEvent.selectOptions(select, 'Fuel')
  await press('Move and delete')
  await dialogClosed('alertdialog')
  expect(remove).toHaveBeenCalledOnce()
})

test('offers to move transactions that were added in the meantime', async () => {
  const { server } = await open({
    'DELETE /categories/1': () => {
      server.categories = [{ ...fuel, transactionCount: 1 }, rent, salary, uncategorised]
      return problem(409, 'This category has transactions.')
    },
  })
  await press('Delete Fuel')
  await screen.findByRole('alertdialog')
  await press('Delete')
  expect(await screen.findByLabelText('Move transactions to')).toBeVisible()
  expect(screen.getByRole('alert')).toHaveTextContent('This category has transactions.')
})

test('a failed load can be retried', async () => {
  let attempts = 0
  mockApi({
    'GET /auth/status': () => Response.json(signedIn),
    'GET /categories': () =>
      ++attempts === 1 ? problem(400, 'Something went wrong') : Response.json([fuel]),
  })
  renderApp('/categories', signedIn)
  expect(await screen.findByRole('alert')).toHaveTextContent("Couldn't load your categories.")
  await press('Try again')
  expect(await screen.findByText('Fuel')).toBeVisible()
})
