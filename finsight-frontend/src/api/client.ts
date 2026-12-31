const BASE_PATH = '/api/v1'

/** RFC 9457 Problem Details, as returned by the backend for every error. */
export interface ProblemDetails {
  type?: string
  title?: string
  status?: number
  detail?: string
  instance?: string
  /** Extension members, such as field-level validation errors. */
  [extension: string]: unknown
}

export class ApiError extends Error {
  readonly status: number
  readonly problem: ProblemDetails

  constructor(status: number, problem: ProblemDetails) {
    super(problem.detail ?? problem.title ?? `Request failed with status ${status}`)
    this.name = 'ApiError'
    this.status = status
    this.problem = problem
  }
}

function csrfToken(): string | undefined {
  const cookie = document.cookie.split('; ').find((c) => c.startsWith('XSRF-TOKEN='))
  return cookie && decodeURIComponent(cookie.slice('XSRF-TOKEN='.length))
}

async function readProblem(response: Response): Promise<ProblemDetails> {
  // Errors from a proxy, such as a 502 while the app restarts, are not JSON.
  if (!response.headers.get('Content-Type')?.includes('json')) return {}
  return (await response.json()) as ProblemDetails
}

async function send(
  method: string,
  path: string,
  body?: unknown,
  accept = 'application/json',
): Promise<Response> {
  // The browser sets the content type of a file upload itself, because it includes the boundary.
  const upload = body instanceof FormData
  const headers = new Headers({ Accept: `${accept}, application/problem+json` })
  if (body !== undefined && !upload) headers.set('Content-Type', 'application/json')
  if (method !== 'GET') {
    const token = csrfToken()
    if (token) headers.set('X-XSRF-TOKEN', token)
  }

  const response = await fetch(BASE_PATH + path, {
    method,
    headers,
    body: body === undefined || upload ? body : JSON.stringify(body),
  })

  if (!response.ok) throw new ApiError(response.status, await readProblem(response))
  return response
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const response = await send(method, path, body)
  const text = await response.text()
  return (text ? JSON.parse(text) : undefined) as T
}

/** Calls the backend. Paths are relative to `/api/v1`, for example `/accounts`. */
export const api = {
  get: <T>(path: string) => request<T>('GET', path),
  post: <T>(path: string, body?: unknown) => request<T>('POST', path, body),
  put: <T>(path: string, body?: unknown) => request<T>('PUT', path, body),
  delete: <T>(path: string) => request<T>('DELETE', path),
  /** Gets a file exactly as sent: reading it as text would drop a byte order mark. */
  download: async (path: string, type: string) => (await send('GET', path, undefined, type)).blob(),
}
