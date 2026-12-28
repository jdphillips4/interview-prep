import { useMutation } from '@tanstack/react-query'
import { useState } from 'react'
import type { SubmitEvent } from 'react'
import { Link } from 'react-router'
import { createCard } from '../api/reviews'
import { TextField } from '../components/TextField'
import { errorMessage, fieldErrors } from '../components/errors'

export function NewCardPage() {
  const [skill, setSkill] = useState('')
  const [question, setQuestion] = useState('')
  const [answer, setAnswer] = useState('')
  const mutation = useMutation({
    mutationFn: createCard,
    onSuccess: () => {
      // Keep the skill, because people often write several cards about one.
      setQuestion('')
      setAnswer('')
    },
  })
  const fields = fieldErrors(mutation.error)

  function handleSubmit(event: SubmitEvent) {
    event.preventDefault()
    mutation.mutate({ skill, question, answer })
  }

  return (
    <form className="wide" onSubmit={handleSubmit} noValidate>
      <h2>Write a card</h2>
      <p>Only you will see it.</p>
      {mutation.isError && <p role="alert">{errorMessage(mutation.error)}</p>}
      {mutation.isSuccess && <p role="status">Card saved.</p>}
      <TextField id="skill" label="Skill" value={skill} onChange={setSkill} error={fields.skill} />
      <TextField id="question" label="Question" value={question} onChange={setQuestion} error={fields.question} />
      <TextField id="answer" label="Answer" multiline value={answer} onChange={setAnswer} error={fields.answer} />
      <button type="submit" disabled={mutation.isPending}>
        {mutation.isPending ? 'Saving…' : 'Save card'}
      </button>
      <Link to="/review">Back to review</Link>
    </form>
  )
}
