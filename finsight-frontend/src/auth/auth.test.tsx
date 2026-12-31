import { act, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, test, vi } from 'vitest'
import { api } from '@/api/client'
import { mockApi, problem, renderApp } from '@/test/app'
import type { AuthStatus } from './session'

const PASSWORD = 'correct horse battery'
const signedOut: AuthStatus = { setupRequired: false, username: null }
const signedIn: AuthStatus = { setupRequired: false, username: 'asha' }
const newInstall: AuthStatus = { setupRequired: true, username: null }

const heading = (name: string) => screen.findByRole('heading', { level: 1, name })
const field = (name: string) => screen.getByLabelText(name)
const press = (name: string) => userEvent.click(screen.getByRole('button', { name }))

/** A backend that remembers who is signed in. */
function backend(initial: AuthStatus, handlers: Parameters<typeof mockApi>[0] = {}) {
  const server = { status: initial }
  const signIn = () => Response.json((server.status = signedIn))
  const fetchMock = mockApi({
    'GET /auth/status': () => Response.json(server.status),
    'POST /auth/login': signIn,
    'POST /auth/setup': signIn,
    'POST /auth/logout': () => {
      server.status = signedOut
      return new Response(null, { status: 204 })
    },
    ...handlers,
  })
  return { server, fetchMock }
}

async function logIn() {
  await userEvent.type(field('Username'), 'asha')
  await userEvent.type(field('Password'), PASSWORD)
  await press('Sign in')
}

afterEach(() => {
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
})

test.each([
  ['a new install', newInstall, '/settings', 'Set up Finsight'],
  ['a new install', newInstall, '/login', 'Set up Finsight'],
  ['signed out', signedOut, '/settings', 'Sign in'],
  ['signed out', signedOut, '/setup', 'Sign in'],
  ['signed in', signedIn, '/login', 'Dashboard'],
  ['signed in', signedIn, '/setup', 'Dashboard'],
])('%s (%o) at %s shows "%s"', async (_, status, path, title) => {
  backend(status)
  renderApp(path)
  expect(await heading(title)).toBeVisible()
})

test('signing in returns to the page that was asked for', async () => {
  const { fetchMock } = backend(signedOut)
  const { router } = renderApp('/transactions?type=EXPENSE')
  await heading('Sign in')
  await userEvent.click(screen.getByRole('checkbox', { name: 'Remember me for 30 days' }))
  await logIn()

  expect(await heading('Transactions')).toBeVisible()
  expect(router.state.location.search).toBe('?type=EXPENSE')
  const login = fetchMock.mock.calls.find(([url]) => url === '/api/v1/auth/login')
  expect(JSON.parse(login?.[1]?.body as string)).toEqual({
    username: 'asha',
    password: PASSWORD,
    rememberMe: true,
  })
})

test.each([
  [401, 'Incorrect username or password'],
  [429, 'Too many attempts. Try again in 60 seconds.'],
])('a %i while signing in is explained', async (status, detail) => {
  backend(signedOut, { 'POST /auth/login': () => problem(status, detail) })
  renderApp('/login')
  await heading('Sign in')
  await logIn()
  expect(await screen.findByRole('alert')).toHaveTextContent(detail)
  expect(field('Password')).toHaveValue(PASSWORD)
  expect(field('Password')).toHaveFocus()
})

test('a password can be shown while typing it', async () => {
  backend(signedOut)
  renderApp('/login')
  await heading('Sign in')
  await userEvent.type(field('Password'), PASSWORD)
  expect(field('Password')).toHaveAttribute('type', 'password')
  await press('Show password')
  expect(field('Password')).toHaveAttribute('type', 'text')
  expect(field('Password')).toHaveFocus()
  await press('Show password')
  expect(field('Password')).toHaveAttribute('type', 'password')
})

test('signing in without a password asks for one and sends nothing', async () => {
  const { fetchMock } = backend(signedOut)
  renderApp('/login')
  await heading('Sign in')
  await userEvent.type(field('Username'), 'asha')
  await press('Sign in')
  expect(await screen.findByText('Enter your password')).toBeVisible()
  expect(field('Password')).toBeInvalid()
  expect(fetchMock.mock.calls.every(([, init]) => init?.method === 'GET')).toBe(true)
})

test('an expired session clears the data, signs out and comes back to the same page', async () => {
  const { server } = backend(signedIn, {
    'GET /accounts': () => problem(401, 'Sign in to continue'),
  })
  const { client } = renderApp('/settings', signedIn)
  await heading('Settings')
  client.setQueryData(['transactions'], [{ amount: 125050 }])

  server.status = signedOut
  await act(() =>
    client
      .fetchQuery({ queryKey: ['accounts'], queryFn: () => api.get('/accounts') })
      .catch(() => undefined),
  )

  await heading('Sign in')
  expect(client.getQueryData(['transactions'])).toBeUndefined()
  await logIn()
  expect(await heading('Settings')).toBeVisible()
})

test('signing out clears the data and shows the sign-in page', async () => {
  backend(signedIn)
  const { client } = renderApp('/settings', signedIn)
  client.setQueryData(['accounts'], [{ name: 'Savings' }])
  await press('Sign out')
  expect(await heading('Sign in')).toBeVisible()
  expect(client.getQueryData(['accounts'])).toBeUndefined()
})

test('signing in after signing out opens the dashboard', async () => {
  backend(signedIn)
  renderApp('/settings', signedIn)
  await press('Sign out')
  await heading('Sign in')
  await logIn()
  expect(await heading('Dashboard')).toBeVisible()
})

test('a failed sign-out keeps the user signed in', async () => {
  backend(signedIn, { 'POST /auth/logout': () => problem(500, 'Something went wrong') })
  renderApp('/settings', signedIn)
  await press('Sign out')
  await waitFor(() => expect(screen.getByRole('button', { name: 'Sign out' })).toBeEnabled())
  expect(await heading('Settings')).toBeVisible()
})

async function fillSetup(password = PASSWORD, repeated = password) {
  await heading('Set up Finsight')
  await userEvent.type(field('Setup code'), 'ABCD-EFGH-JKMN')
  await userEvent.type(field('Username'), 'asha')
  await userEvent.type(field('Password'), password)
  await userEvent.type(field('Repeat password'), repeated)
  await press('Create user')
}

test('setup creates the user and opens the dashboard', async () => {
  backend(newInstall)
  renderApp('/')
  await fillSetup()
  expect(await heading('Dashboard')).toBeVisible()
})

test('setup shows a wrong code beside its field', async () => {
  backend(newInstall, {
    'POST /auth/setup': () =>
      problem(400, 'Validation failed', {
        errors: [{ field: 'setupCode', message: 'is incorrect' }],
      }),
  })
  renderApp('/')
  await fillSetup()
  expect(await screen.findByText('Setup code is incorrect')).toBeVisible()
  expect(field('Setup code')).toBeInvalid()
  expect(field('Setup code')).toHaveFocus()
})

test('setup that was completed elsewhere leads to the sign-in page', async () => {
  const { server } = backend(newInstall, {
    'POST /auth/setup': () => {
      server.status = signedOut
      return problem(409, 'Setup is already complete')
    },
  })
  renderApp('/')
  await fillSetup()
  expect(await heading('Sign in')).toBeVisible()
})

test.each([
  ['elevenchars', 'elevenchars', 'Use at least 12 characters'],
  ['₹'.repeat(25), '₹'.repeat(25), /Use a shorter password/],
  [PASSWORD, 'something else', "The passwords don't match"],
])('setup refuses the passwords "%s" and "%s"', async (password, repeated, message) => {
  backend(newInstall)
  renderApp('/')
  await fillSetup(password, repeated)
  expect(await screen.findByText(message)).toBeVisible()
})

async function changePassword() {
  await userEvent.type(field('Current password'), PASSWORD)
  await userEvent.type(field('New password'), 'another good password')
  await userEvent.type(field('Repeat new password'), 'another good password')
  await press('Change password')
}

test('counts the characters of a new password', async () => {
  backend(newInstall)
  renderApp('/')
  await heading('Set up Finsight')
  expect(screen.getByText('0 of 12 characters')).toBeVisible()
  await userEvent.type(field('Password'), 'elevenchars')
  expect(screen.getByText('11 of 12 characters')).toBeVisible()
  expect(screen.queryByText('Password is long enough')).not.toBeInTheDocument()
  await userEvent.type(field('Password'), '!')
  expect(screen.getByText('12 characters')).toBeVisible()
  expect(screen.getByText('Password is long enough')).toBeInTheDocument()
})

test('changing the password sends it and empties the form', async () => {
  const received = vi.fn()
  backend(signedIn, {
    'PUT /auth/password': (body) => {
      received(body)
      return new Response(null, { status: 204 })
    },
  })
  renderApp('/settings', signedIn)
  await changePassword()
  await waitFor(() => expect(field('Current password')).toHaveValue(''))
  expect(screen.getByText('0 of 12 characters')).toBeVisible()
  expect(received).toHaveBeenCalledWith({
    currentPassword: PASSWORD,
    newPassword: 'another good password',
  })
})

test('a wrong current password is shown beside its field', async () => {
  backend(signedIn, {
    'PUT /auth/password': () =>
      problem(400, 'Validation failed', {
        errors: [{ field: 'currentPassword', message: 'is incorrect' }],
      }),
  })
  renderApp('/settings', signedIn)
  await changePassword()
  expect(await screen.findByText('Current password is incorrect')).toBeVisible()
  expect(await heading('Settings')).toBeVisible()
})

test('starting offline says so instead of showing the sign-in page', async () => {
  vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(false)
  backend(signedOut, { 'GET /auth/status': () => problem(400, 'unreachable') })
  renderApp('/')
  expect(await screen.findByRole('status')).toHaveTextContent("You're offline")
})

test('an unreachable server can be retried', async () => {
  let broken = true
  backend(signedOut, {
    'GET /auth/status': () => (broken ? problem(400, 'broken') : Response.json(signedIn)),
  })
  renderApp('/')
  await heading("Can't reach Finsight")
  broken = false
  await press('Try again')
  expect(await heading('Dashboard')).toBeVisible()
})
