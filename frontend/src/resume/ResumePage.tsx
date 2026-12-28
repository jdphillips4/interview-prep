import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import type { SubmitEvent } from 'react'
import { deleteResume, fetchResume, saveResume } from '../api/resume'
import { ConfirmButton } from '../components/ConfirmButton'
import { TextField } from '../components/TextField'
import { errorMessage, fieldErrors } from '../components/errors'

const resumeKey = ['resume']

export function ResumePage() {
  // null means no unsaved changes, so the box shows whatever the server has.
  const [draft, setDraft] = useState<string | null>(null)
  const queryClient = useQueryClient()
  const { data: resume, isError } = useQuery({ queryKey: resumeKey, queryFn: fetchResume })
  const saving = useMutation({
    mutationFn: saveResume,
    onSuccess: (saved, submitted) => {
      queryClient.setQueryData(resumeKey, saved)
      // Keep anything typed while the save was running.
      setDraft((current) => (current === submitted ? null : current))
    },
  })
  const deleting = useMutation({
    mutationFn: deleteResume,
    onSuccess: () => {
      queryClient.setQueryData(resumeKey, null)
      setDraft(null)
      saving.reset()
    },
  })

  if (resume === undefined) {
    return isError ? (
      <p role="alert">We couldn't load your resume. Refresh the page to try again.</p>
    ) : (
      <p role="status">Loading resume…</p>
    )
  }

  const content = draft ?? resume?.content ?? ''

  function handleSubmit(event: SubmitEvent) {
    event.preventDefault()
    saving.mutate(content)
  }

  return (
    <section>
      <form className="wide" onSubmit={handleSubmit} noValidate>
        <h2>Resume</h2>
        <p>Before you paste, remove your phone number and home address. We don't need them.</p>
        {saving.isError && <p role="alert">{errorMessage(saving.error)}</p>}
        <TextField
          id="resume"
          label="Resume text"
          multiline
          value={content}
          onChange={setDraft}
          error={fieldErrors(saving.error).content}
          hint="Up to 20,000 characters."
        />
        <button type="submit" disabled={saving.isPending}>
          {saving.isPending ? 'Saving…' : 'Save resume'}
        </button>
        {saving.isSuccess && draft === null && <p role="status">Resume saved.</p>}
      </form>
      {deleting.isError && <p role="alert">{errorMessage(deleting.error)}</p>}
      {resume !== null && (
        <ConfirmButton
          label="Delete resume"
          question="Delete your resume?"
          confirmLabel="Yes, delete it"
          onConfirm={() => deleting.mutate()}
          disabled={deleting.isPending}
        />
      )}
    </section>
  )
}
