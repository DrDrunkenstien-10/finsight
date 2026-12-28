import { QueryClientProvider } from '@tanstack/react-query'
import { render } from '@testing-library/react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { vi } from 'vitest'
import { createQueryClient } from '@/api/queryClient'
import { routes } from '@/app/routes'
import { type AuthStatus, authStatusKey } from '@/auth/session'

/** Renders the whole app at a path. With a `status`, it skips the initial loading state. */
export function renderApp(path: string, status?: AuthStatus) {
  const client = createQueryClient()
  if (status) client.setQueryData(authStatusKey, status)
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  render(
    <QueryClientProvider client={client}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
  return { client, router }
}

/** Answers `fetch` by "METHOD /path". Handlers get the parsed body, or the `FormData` of an upload. */
export function mockApi(handlers: Record<string, (body: unknown) => Response>) {
  const fetchMock = vi.fn<typeof fetch>((input, init) => {
    const key = `${init?.method} ${(input as string).replace('/api/v1', '')}`
    const handler = handlers[key]
    if (!handler) return Promise.reject(new Error(`Unexpected request: ${key}`))
    const body =
      typeof init?.body === 'string'
        ? (JSON.parse(init.body) as unknown)
        : (init?.body ?? undefined)
    return Promise.resolve(handler(body))
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

export function problem(status: number, detail: string, extra: object = {}) {
  return new Response(JSON.stringify({ status, detail, ...extra }), {
    status,
    headers: { 'Content-Type': 'application/problem+json' },
  })
}
