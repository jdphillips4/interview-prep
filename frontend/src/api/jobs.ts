import { apiGet, apiSend } from './client'

/** Matches JobStatus in the backend. */
export type JobStatus = 'PROCESSING' | 'NEEDS_REVIEW' | 'READY' | 'FAILED'

/** Matches JobSummary in the backend. */
export interface JobSummary {
  id: number
  title: string
  company: string
  createdAt: string
  status: JobStatus
}

/** Matches JobSkillResponse in the backend. */
export interface JobSkill {
  id: number
  name: string
  category: string
  importance: 'REQUIRED' | 'NICE_TO_HAVE'
  /** The words in the posting that mention the skill. */
  evidence: string
}

/** Matches JobResponse in the backend. */
export interface Job extends JobSummary {
  description: string
  skills: JobSkill[]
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

/** Tries again to find the skills of a job that failed. */
export async function retryJob(id: number): Promise<Job> {
  const response = await apiSend('POST', `/api/jobs/${id}/retry`)
  return (await response.json()) as Job
}

export async function deleteJob(id: number): Promise<void> {
  await apiSend('DELETE', `/api/jobs/${id}`)
}
