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

export type Importance = 'REQUIRED' | 'NICE_TO_HAVE'

/** Matches JobSkillResponse in the backend. */
export interface JobSkill {
  id: number
  name: string
  category: string
  importance: Importance
  /** The words in the posting that mention the skill, or null if the user added it. */
  evidence: string | null
  /** How many cards the user has for this skill. */
  cardCount: number
  cardStatus: 'NONE' | 'GENERATING' | 'READY' | 'FAILED'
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

export interface ConfirmedSkill {
  name: string
  importance: Importance
}

/** Replaces the job's skills with the user's list and starts making cards. */
export async function confirmSkills(id: number, skills: ConfirmedSkill[]): Promise<Job> {
  const response = await apiSend('PUT', `/api/jobs/${id}/skills`, { skills })
  return (await response.json()) as Job
}

/** Tries again to find a job's skills or to make its cards, whichever failed. */
export async function retryJob(id: number): Promise<Job> {
  const response = await apiSend('POST', `/api/jobs/${id}/retry`)
  return (await response.json()) as Job
}

export async function deleteJob(id: number): Promise<void> {
  await apiSend('DELETE', `/api/jobs/${id}`)
}
