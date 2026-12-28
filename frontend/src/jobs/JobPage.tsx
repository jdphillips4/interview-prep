import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate, useParams } from 'react-router'
import { ApiError } from '../api/client'
import { deleteJob, fetchJob } from '../api/jobs'
import type { Job } from '../api/jobs'
import { ConfirmButton } from '../components/ConfirmButton'
import { errorMessage } from '../components/errors'
import { JobSkills } from './JobSkills'
import { jobKey, jobsKey, pollInterval } from './jobKeys'

/** Is anything still happening in the background for this job? */
function isWorking(job: Job): boolean {
  return job.status === 'PROCESSING' || job.skills.some((skill) => skill.cardStatus === 'GENERATING')
}

export function JobPage() {
  const { jobId = '' } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { data: job, error } = useQuery({
    queryKey: jobKey(jobId),
    queryFn: () => fetchJob(jobId),
    // Check again every 2 seconds until the background work is finished, then stop.
    refetchInterval: (query) => (query.state.data && isWorking(query.state.data) ? pollInterval : false),
  })
  const deletion = useMutation({
    mutationFn: deleteJob,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: jobsKey, exact: true })
      await navigate('/', { replace: true })
    },
  })

  // 400 means the id in the URL isn't a number, so there's no such job either.
  if (error instanceof ApiError && (error.status === 404 || error.status === 400)) {
    return (
      <p>
        We couldn't find that job. <Link to="/">Back to your jobs</Link>
      </p>
    )
  }

  if (job === undefined) {
    return error ? (
      <p role="alert">We couldn't load this job. Refresh the page to try again.</p>
    ) : (
      <p role="status">Loading job…</p>
    )
  }

  return (
    <article>
      <h2>{job.title}</h2>
      <p>
        {job.company}. Saved {new Date(job.createdAt).toLocaleDateString()}.
      </p>
      <JobSkills job={job} />
      <h3>Job description</h3>
      <p className="pasted">{job.description}</p>
      {deletion.isError && <p role="alert">{errorMessage(deletion.error)}</p>}
      <ConfirmButton
        label="Delete job"
        question="Delete this job?"
        confirmLabel="Yes, delete it"
        onConfirm={() => deletion.mutate(job.id)}
        disabled={deletion.isPending}
      />
    </article>
  )
}
