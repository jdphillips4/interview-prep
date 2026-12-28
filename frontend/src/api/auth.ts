import { ApiError, apiGet, apiSend } from './client'

/** Matches UserResponse in the backend. */
export interface User {
  id: number
  email: string
}

export interface Credentials {
  email: string
  password: string
}

/** Returns null when nobody is logged in, because that's a normal answer and not a failure. */
export async function fetchCurrentUser(): Promise<User | null> {
  try {
    return await apiGet<User>('/api/me')
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      return null
    }
    throw error
  }
}

export async function signup(credentials: Credentials): Promise<User> {
  const response = await apiSend('POST', '/api/auth/signup', credentials)
  return (await response.json()) as User
}

export async function login(credentials: Credentials): Promise<User> {
  const response = await apiSend('POST', '/api/auth/login', credentials)
  return (await response.json()) as User
}

export async function logout(): Promise<void> {
  await apiSend('POST', '/api/auth/logout')
}

export async function deleteAccount(): Promise<void> {
  await apiSend('DELETE', '/api/me')
}
