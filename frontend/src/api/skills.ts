/** Matches SkillResponse in the backend. */
export interface Skill {
  id: number
  name: string
  category: string
}

export async function fetchSkills(): Promise<Skill[]> {
  const response = await fetch('/api/skills')

  // fetch only rejects on network failures, so we check for 4xx and 5xx ourselves.
  if (!response.ok) {
    throw new Error(`Loading skills failed with status ${response.status}`)
  }

  return (await response.json()) as Skill[]
}
