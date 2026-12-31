import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { toast } from 'sonner'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { todayIso } from '@/lib/date'
import { mockApi, problem, renderApp } from '@/test/app'
import type { Backup } from './backupQueries'

const signedIn = { setupRequired: false, username: 'asha' }

const times = { createdAt: '2026-12-01T10:00:00Z', updatedAt: '2026-12-01T10:00:00Z' }

const backup: Backup = {
  formatVersion: 1,
  createdAt: '2026-12-31T10:00:00Z',
  accounts: [{ id: 1, name: 'SBI', type: 'BANK', openingBalance: 100, archived: false, ...times }],
  categories: [
    { id: 1, name: 'Uncategorised', kind: 'INCOME', system: true, ...times },
    { id: 2, name: 'Uncategorised', kind: 'EXPENSE', system: true, ...times },
  ],
  transactions: [],
  gpayAccountMatches: [],
}

const saved = vi.fn<(name: string, content: Blob) => void>()

beforeEach(() => {
  // jsdom has neither object URLs nor downloads.
  let content: Blob
  vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
    this: HTMLAnchorElement,
  ) {
    saved(this.download, content)
  })
  URL.createObjectURL = vi.fn((blob: Blob) => {
    content = blob
    return 'blob:backup'
  })
  URL.revokeObjectURL = vi.fn()
})

afterEach(() => {
  saved.mockReset()
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
})

function open(handlers: Parameters<typeof mockApi>[0] = {}) {
  mockApi({ 'GET /auth/status': () => Response.json(signedIn), ...handlers })
  return renderApp('/settings', signedIn)
}

const press = (name: string) => userEvent.click(screen.getByRole('button', { name }))
const picker = () => screen.getByLabelText<HTMLInputElement>('Backup file')

async function choose(content: string) {
  await userEvent.upload(picker(), new File([content], 'b.json', { type: 'application/json' }))
  await press('Restore…')
}

async function openDialog(content: unknown = backup) {
  await choose(JSON.stringify(content))
  return within(await screen.findByRole('alertdialog'))
}

const dialogClosed = () =>
  waitFor(() => expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument())

test('downloads the backup as a dated file', async () => {
  open({ 'GET /backup': () => Response.json(backup) })
  await press('Download backup')
  await waitFor(() => expect(saved).toHaveBeenCalledOnce())
  const [name, content] = saved.mock.calls[0]
  expect(name).toBe(`finsight-backup-${todayIso()}.json`)
  expect(JSON.parse(await content.text())).toEqual(backup)
})

test('shows why a download failed', async () => {
  open({ 'GET /backup': () => problem(500, 'Something went wrong') })
  await press('Download backup')
  expect(await screen.findByText('Something went wrong')).toBeVisible()
  expect(saved).not.toHaveBeenCalled()
})

test('needs a file', async () => {
  open()
  await press('Restore…')
  expect(picker()).toHaveAccessibleDescription('Choose a file')
})

test.each(['not json', 'null', '[]', '{"formatVersion": 1}'])('refuses %s', async (content) => {
  open()
  await choose(content)
  await waitFor(() =>
    expect(picker()).toHaveAccessibleDescription("This file isn't a Finsight backup"),
  )
  expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument()
})

test('describes the backup, and sends nothing after Cancel', async () => {
  const restore = vi.fn()
  open({ 'POST /backup/restore': restore })
  const dialog = await openDialog()
  expect(
    dialog.getByText(/from 31\/12\/2026 has 1 account, 2 categories and 0 transactions/),
  ).toBeVisible()
  await press('Cancel')
  await dialogClosed()
  expect(restore).not.toHaveBeenCalled()
})

test('restores the file and forgets the data shown before', async () => {
  const sent = vi.fn()
  const success = vi.spyOn(toast, 'success')
  const { client } = open({
    'POST /backup/restore': (body) => {
      sent(body)
      return new Response(null, { status: 204 })
    },
  })
  client.setQueryData(['accounts'], [])
  await openDialog()
  await press('Restore')
  await dialogClosed()
  expect(success).toHaveBeenCalledWith('Backup restored')
  expect(sent).toHaveBeenCalledExactlyOnceWith(backup)
  expect(client.getQueryData(['accounts'])).toBeUndefined()
  expect(client.getQueryData(['auth', 'status'])).toMatchObject(signedIn)
  await press('Restore…')
  expect(picker()).toHaveAccessibleDescription('Choose a file')
})

test('keeps the dialog open to show why a restore failed', async () => {
  open({ 'POST /backup/restore': () => problem(422, 'This backup is damaged') })
  const dialog = await openDialog()
  await press('Restore')
  expect(await dialog.findByText('This backup is damaged')).toBeVisible()
  await press('Cancel')
  await dialogClosed()
  // The error is gone when the dialog opens again.
  expect((await openDialog()).queryByText('This backup is damaged')).not.toBeInTheDocument()
})
