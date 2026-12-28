import { ApiError } from '../api/client'

/** Text to show for a failed request. */
export function errorMessage(error: unknown): string {
  return error instanceof ApiError ? error.message : "We couldn't reach the server. Please try again."
}

/** Problems with specific fields, by field name. Empty if the error isn't about fields. */
export function fieldErrors(error: unknown): Partial<Record<string, string>> {
  return error instanceof ApiError ? error.fields : {}
}
