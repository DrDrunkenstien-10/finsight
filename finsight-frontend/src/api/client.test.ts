import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { api, ApiError } from './client'

const fetchMock = vi.fn<typeof fetch>()

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock)
  document.cookie = 'XSRF-TOKEN=a%2Bb'
})

afterEach(() => {
  fetchMock.mockReset()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; max-age=0'
})

function sentHeaders() {
  return new Headers(fetchMock.mock.calls[0][1]?.headers)
}

async function failure(promise: Promise<unknown>): Promise<ApiError> {
  const error = await promise.then(
    () => undefined,
    (e: unknown) => e,
  )
  expect(error).toBeInstanceOf(ApiError)
  return error as ApiError
}

test('GET returns JSON and sends no CSRF header', async () => {
  fetchMock.mockResolvedValue(Response.json([{ id: 1 }]))

  await expect(api.get('/accounts')).resolves.toEqual([{ id: 1 }])
  expect(fetchMock.mock.calls[0][0]).toBe('/api/v1/accounts')
  expect(sentHeaders().has('X-XSRF-TOKEN')).toBe(false)
})

test.each(['post', 'put', 'delete'] as const)('%s sends the CSRF header', async (method) => {
  fetchMock.mockResolvedValue(new Response(null, { status: 204 }))

  await expect(api[method]('/accounts/1')).resolves.toBeUndefined()
  expect(sentHeaders().get('X-XSRF-TOKEN')).toBe('a+b')
})

test('POST sends a JSON body', async () => {
  fetchMock.mockResolvedValue(Response.json({ id: 1 }, { status: 201 }))

  await api.post('/accounts', { name: 'SBI' })
  expect(fetchMock.mock.calls[0][1]?.body).toBe('{"name":"SBI"}')
  expect(sentHeaders().get('Content-Type')).toBe('application/json')
})

test('Problem Details become an ApiError that keeps field errors', async () => {
  const problem = {
    title: 'Bad Request',
    detail: 'Validation failed',
    errors: [{ field: 'name', message: 'must not be blank' }],
  }
  fetchMock.mockResolvedValue(
    new Response(JSON.stringify(problem), {
      status: 400,
      headers: { 'Content-Type': 'application/problem+json' },
    }),
  )

  const error = await failure(api.post('/accounts', {}))
  expect(error.status).toBe(400)
  expect(error.message).toBe('Validation failed')
  expect(error.problem).toEqual(problem)
})

test('a non-JSON error still becomes an ApiError', async () => {
  fetchMock.mockResolvedValue(
    new Response('<h1>Bad Gateway</h1>', { status: 502, headers: { 'Content-Type': 'text/html' } }),
  )

  const error = await failure(api.get('/accounts'))
  expect(error.status).toBe(502)
  expect(error.message).toBe('Request failed with status 502')
})

test('download asks for the type and returns the file', async () => {
  fetchMock.mockResolvedValue(new Response('a,b'))

  const file = await api.download('/transactions/export', 'text/csv')
  expect(await file.text()).toBe('a,b')
  expect(sentHeaders().get('Accept')).toBe('text/csv, application/problem+json')
})

test('a failed download becomes an ApiError', async () => {
  fetchMock.mockResolvedValue(Response.json({ detail: 'Validation failed' }, { status: 400 }))

  const error = await failure(api.download('/transactions/export', 'text/csv'))
  expect(error.message).toBe('Validation failed')
})
