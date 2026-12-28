import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { fetchJobs } from '../api/jobs'
import type { JobStatus } from '../api/jobs'
import { jobsKey, pollInterval } from './jobKeys'

const statusLabels: Record<JobStatus, string> = {
  PROCESSING: 'Finding skills…',
  NEEDS_REVIEW: 'Check the skills',
  READY: 'Ready',
  FAILED: 'Needs a retry',
}

export function JobsPage() {
  const { data: jobs, isError } = useQuery({
    queryKey: jobsKey,
    queryFn: fetchJobs,
    refetchInterval: (query) =>
      query.state.data?.some((job) => job.status === 'PROCESSING') ? pollInterval : false,
  })

  return (
    <section>
      <h2>Jobs</h2>
      <p>
        <Link to="/jobs/new">Add a job</Link>
      </p>
      {jobs === undefined ? (
        isError ? (
          <p role="alert">We couldn't load your jobs. Refresh the page to try again.</p>
        ) : (
          <p role="status">Loading jobs…</p>
        )
      ) : jobs.length === 0 ? (
        <p>No jobs yet. Add one you want to prepare for.</p>
      ) : (
        <ul>
          {jobs.map((job) => (
            <li key={job.id}>
              <Link to={`/jobs/${job.id}`}>{job.title}</Link>, {job.company}
              <span className="hint"> · {statusLabels[job.status]}</span>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
