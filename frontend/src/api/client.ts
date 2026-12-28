/** Matches ApiError in the backend. */
interface ErrorBody {
  code: string
  message: string
  fields: Record<string, string>
}

export class ApiError extends Error {
  readonly status: number
  readonly code: string
  /** Problems with specific form fields, by field name. */
  readonly fields: Record<string, string>

  constructor(status: number, body: ErrorBody) {
    super(body.message)
    this.name = 'ApiError'
    this.status = status
    this.code = body.code
    this.fields = body.fields
  }
}

function readCsrfToken(): string | undefined {
  return document.cookie
    .split('; ')
    .find((cookie) => cookie.startsWith('XSRF-TOKEN='))
    ?.slice('XSRF-TOKEN='.length)
}

/** The server sets the token cookie on any response, so ask for one if it's missing. */
async function getCsrfToken(): Promise<string> {
  if (!readCsrfToken()) {
    await fetch('/api/me')
  }
  return readCsrfToken() ?? ''
}

async function toApiError(response: Response): Promise<ApiError> {
  try {
    const body = (await response.json()) as Partial<ErrorBody>
    if (typeof body.code === 'string' && typeof body.message === 'string') {
      return new ApiError(response.status, {
        code: body.code,
        message: body.message,
        fields: body.fields ?? {},
      })
    }
  } catch {
    // Not JSON, for example when the server is down and a proxy answers.
  }
  return new ApiError(response.status, {
    code: 'unknown',
    message: 'Something went wrong. Please try again.',
    fields: {},
  })
}

export async function apiGet<T>(path: string): Promise<T> {
  // fetch only rejects on network failures, so we check for 4xx and 5xx ourselves.
  const response = await fetch(path)
  if (!response.ok) {
    throw await toApiError(response)
  }
  return (await response.json()) as T
}

/** Returns the raw response, because some endpoints answer with no body. */
export async function apiSend(
  method: 'POST' | 'PUT' | 'DELETE',
  path: string,
  body?: unknown,
): Promise<Response> {
  const headers: Record<string, string> = { 'X-XSRF-TOKEN': await getCsrfToken() }
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
  }
  const response = await fetch(path, { method, headers, body: JSON.stringify(body) })
  if (!response.ok) {
    throw await toApiError(response)
  }
  return response
}
