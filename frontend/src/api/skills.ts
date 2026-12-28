import { apiGet } from './client'

/** Matches SkillResponse in the backend. */
export interface Skill {
  id: number
  name: string
  category: string
}

export function fetchSkills(): Promise<Skill[]> {
  return apiGet<Skill[]>('/api/skills')
}
