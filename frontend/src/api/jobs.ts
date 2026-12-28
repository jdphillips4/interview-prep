import { apiGet, apiSend } from './client'

/** Matches JobSummary in the backend. */
export interface JobSummary {
  id: number
  title: string
  company: string
  createdAt: string
}

/** Matches JobResponse in the backend. */
export interface Job extends JobSummary {
  description: string
}

export interface NewJob {
  title: string
  company: string
  description: string
}

export function fetchJobs(): Promise<JobSummary[]> {
  return apiGet<JobSummary[]>('/api/jobs')
}

export function fetchJob(id: string): Promise<Job> {
  return apiGet<Job>(`/api/jobs/${encodeURIComponent(id)}`)
}

export async function createJob(job: NewJob): Promise<Job> {
  const response = await apiSend('POST', '/api/jobs', job)
  return (await response.json()) as Job
}

export async function deleteJob(id: number): Promise<void> {
  await apiSend('DELETE', `/api/jobs/${id}`)
}
