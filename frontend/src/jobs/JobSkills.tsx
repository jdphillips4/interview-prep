import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { retryJob } from '../api/jobs'
import type { Job, JobSkill } from '../api/jobs'
import { errorMessage } from '../components/errors'
import { SkillEditor } from './SkillEditor'
import { jobKey, jobsKey } from './jobKeys'

/** The skills section of the job page. What it shows depends on how far the job is. */
export function JobSkills({ job }: { job: Job }) {
  const [editing, setEditing] = useState(false)
  const queryClient = useQueryClient()
  const retry = useMutation({
    mutationFn: () => retryJob(job.id),
    onSuccess: async (updated) => {
      // Work has started again, so the page goes back to checking on it.
      queryClient.setQueryData(jobKey(String(job.id)), updated)
      await queryClient.invalidateQueries({ queryKey: jobsKey, exact: true })
    },
  })
  const retryButton = (
    <button type="button" onClick={() => retry.mutate()} disabled={retry.isPending}>
      Try again
    </button>
  )

  if (job.status === 'PROCESSING') {
    return <p role="status">Finding the skills in this job. This can take a few minutes…</p>
  }

  if (job.status === 'NEEDS_REVIEW' || editing) {
    return <SkillEditor job={job} onSaved={() => setEditing(false)} />
  }

  if (job.status === 'FAILED') {
    return (
      <>
        <p role="alert">{retry.isError ? errorMessage(retry.error) : "We couldn't find the skills for this job."}</p>
        {retryButton}
        <p>Or add them yourself:</p>
        <SkillEditor job={job} />
      </>
    )
  }

  return (
    <>
      {job.skills.some((skill) => skill.cardCount > 0) && (
        <p>
          <Link to={`/review?jobId=${job.id}`}>Review this job's cards</Link>
        </p>
      )}
      {job.skills.some((skill) => skill.cardStatus === 'FAILED') && (
        <>
          <p role="alert">{retry.isError ? errorMessage(retry.error) : "We couldn't make some of the cards."}</p>
          {retryButton}
        </>
      )}
      <SkillList title="Required" skills={job.skills.filter((skill) => skill.importance === 'REQUIRED')} />
      <SkillList title="Nice to have" skills={job.skills.filter((skill) => skill.importance === 'NICE_TO_HAVE')} />
      <button type="button" onClick={() => setEditing(true)}>
        Edit skills
      </button>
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
            <strong>{skill.name}</strong> <span className="hint">· {cardText(skill)}</span>
            {skill.evidence && <blockquote className="hint">“{skill.evidence}”</blockquote>}
          </li>
        ))}
      </ul>
    </>
  )
}

function cardText({ cardStatus, cardCount }: JobSkill): string {
  if (cardStatus === 'GENERATING') {
    return 'Making cards…'
  }
  if (cardCount === 0) {
    return cardStatus === 'FAILED' ? 'Cards failed' : 'No cards yet'
  }
  return cardCount === 1 ? '1 card' : `${cardCount} cards`
}
