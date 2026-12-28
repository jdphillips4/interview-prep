import { useMutation, useQueryClient } from '@tanstack/react-query'
import { retryJob } from '../api/jobs'
import type { Job, JobSkill } from '../api/jobs'
import { errorMessage } from '../components/errors'
import { jobKey, jobsKey } from './jobKeys'

/** The skills section of the job page. What it shows depends on how far the background work is. */
export function JobSkills({ job }: { job: Job }) {
  const queryClient = useQueryClient()
  const retry = useMutation({
    mutationFn: () => retryJob(job.id),
    onSuccess: async (updated) => {
      // The job is processing again, so the page goes back to checking on it.
      queryClient.setQueryData(jobKey(String(job.id)), updated)
      await queryClient.invalidateQueries({ queryKey: jobsKey, exact: true })
    },
  })

  if (job.status === 'PROCESSING') {
    return <p role="status">Finding the skills in this job. This can take a few minutes…</p>
  }

  if (job.status === 'FAILED') {
    return (
      <>
        <p role="alert">{retry.isError ? errorMessage(retry.error) : "We couldn't find the skills for this job."}</p>
        <button type="button" onClick={() => retry.mutate()} disabled={retry.isPending}>
          Try again
        </button>
      </>
    )
  }

  if (job.skills.length === 0) {
    return <p>We didn't find any technical skills in this posting.</p>
  }

  return (
    <>
      <SkillList title="Required" skills={job.skills.filter((skill) => skill.importance === 'REQUIRED')} />
      <SkillList title="Nice to have" skills={job.skills.filter((skill) => skill.importance === 'NICE_TO_HAVE')} />
    </>
  )
}

function SkillList({ title, skills }: { title: string; skills: JobSkill[] }) {
  if (skills.length === 0) {
    return null
  }

  return (
    <>
      <h3>{title}</h3>
      <ul aria-label={title}>
        {skills.map((skill) => (
          <li key={skill.id}>
            <strong>{skill.name}</strong>
            <blockquote className="hint">“{skill.evidence}”</blockquote>
          </li>
        ))}
      </ul>
    </>
  )
}
