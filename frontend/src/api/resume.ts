import { ApiError, apiGet, apiSend } from './client'

/** Matches ResumeResponse in the backend. */
export interface Resume {
  content: string
  updatedAt: string
}

/** Returns null when there's no resume yet, because that's a normal answer and not a failure. */
export async function fetchResume(): Promise<Resume | null> {
  try {
    return await apiGet<Resume>('/api/resume')
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      return null
    }
    throw error
  }
}

export async function saveResume(content: string): Promise<Resume> {
  const response = await apiSend('PUT', '/api/resume', { content })
  return (await response.json()) as Resume
}

export async function deleteResume(): Promise<void> {
  await apiSend('DELETE', '/api/resume')
}
