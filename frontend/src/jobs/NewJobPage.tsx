import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import type { SubmitEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { createJob } from '../api/jobs'
import { TextField } from '../components/TextField'
import { errorMessage, fieldErrors } from '../components/errors'
import { jobKey, jobsKey } from './jobKeys'

export function NewJobPage() {
  const [title, setTitle] = useState('')
  const [company, setCompany] = useState('')
  const [description, setDescription] = useState('')
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const mutation = useMutation({
    mutationFn: createJob,
    onSuccess: async (job) => {
      queryClient.setQueryData(jobKey(String(job.id)), job)
      // The saved list is out of date now, so load it again next time it's shown.
      await queryClient.invalidateQueries({ queryKey: jobsKey, exact: true })
      await navigate(`/jobs/${job.id}`)
    },
  })
  const fields = fieldErrors(mutation.error)

  function handleSubmit(event: SubmitEvent) {
    event.preventDefault()
    mutation.mutate({ title, company, description })
  }

  return (
    <form className="wide" onSubmit={handleSubmit} noValidate>
      <h2>Add a job</h2>
      {mutation.isError && <p role="alert">{errorMessage(mutation.error)}</p>}
      <TextField id="title" label="Job title" value={title} onChange={setTitle} error={fields.title} />
      <TextField id="company" label="Company" value={company} onChange={setCompany} error={fields.company} />
      <TextField
        id="description"
        label="Job description"
        multiline
        value={description}
        onChange={setDescription}
        error={fields.description}
        hint="Paste the full text of the posting, up to 20,000 characters."
      />
      <p>We send this text to an AI to find the skills. Leave out anything private.</p>
      <button type="submit" disabled={mutation.isPending}>
        {mutation.isPending ? 'Saving…' : 'Save job'}
      </button>
      <Link to="/">Cancel</Link>
    </form>
  )
}
