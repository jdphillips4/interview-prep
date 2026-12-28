import { useQuery } from '@tanstack/react-query'
import { fetchSkills } from '../api/skills'

export function SkillsPage() {
  const { data: skills, isPending, isError } = useQuery({
    queryKey: ['skills'],
    queryFn: fetchSkills,
  })

  if (isPending) {
    return <p role="status">Loading skills…</p>
  }

  if (isError) {
    return <p role="alert">We couldn't load the skills. Refresh the page to try again.</p>
  }

  if (skills.length === 0) {
    return <p>No skills yet.</p>
  }

  return (
    <section>
      <h2>Skills</h2>
      <ul>
        {skills.map((skill) => (
          <li key={skill.id}>
            {skill.name} ({skill.category})
          </li>
        ))}
      </ul>
    </section>
  )
}
