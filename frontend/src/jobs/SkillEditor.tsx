import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import type { SubmitEvent } from 'react'
import { confirmSkills } from '../api/jobs'
import type { Importance, Job } from '../api/jobs'
import { fetchSkills } from '../api/skills'
import { errorMessage, fieldErrors } from '../components/errors'
import { jobKey, jobsKey } from './jobKeys'

interface EditedSkill {
  name: string
  importance: Importance
  evidence: string | null
}

interface SkillEditorProps {
  job: Job
  onSaved?: () => void
}

/** Lets the user fix the AI's list. Nothing is saved until they confirm. */
export function SkillEditor({ job, onSaved }: SkillEditorProps) {
  // A copy of the list, so changes stay here until they're confirmed.
  const [skills, setSkills] = useState<EditedSkill[]>(job.skills)
  const [newName, setNewName] = useState('')
  const queryClient = useQueryClient()
  const { data: knownSkills } = useQuery({ queryKey: ['skills'], queryFn: fetchSkills })
  const confirmation = useMutation({
    mutationFn: () => confirmSkills(job.id, skills.map(({ name, importance }) => ({ name, importance }))),
    onSuccess: async (updated) => {
      queryClient.setQueryData(jobKey(String(job.id)), updated)
      onSaved?.()
      await queryClient.invalidateQueries({ queryKey: jobsKey, exact: true })
    },
  })

  function addSkill(event: SubmitEvent) {
    event.preventDefault()
    const name = newName.trim()
    const alreadyListed = skills.some((skill) => skill.name.toLowerCase() === name.toLowerCase())
    if (name !== '' && !alreadyListed) {
      setSkills([...skills, { name, importance: 'REQUIRED', evidence: null }])
    }
    setNewName('')
  }

  function changeImportance(name: string, importance: Importance) {
    setSkills(skills.map((skill) => (skill.name === name ? { ...skill, importance } : skill)))
  }

  return (
    <>
      <h3>Check the skills</h3>
      <p>
        {job.skills.length === 0
          ? 'Add the skills this job asks for.'
          : 'An AI found these, so some may be wrong. Remove, change, or add skills, then confirm.'}
      </p>
      <ul className="skill-editor" aria-label="Skills">
        {skills.map((skill) => (
          <li key={skill.name}>
            <strong>{skill.name}</strong>
            <select
              aria-label={`Importance of ${skill.name}`}
              value={skill.importance}
              onChange={(event) => changeImportance(skill.name, event.target.value as Importance)}
            >
              <option value="REQUIRED">Required</option>
              <option value="NICE_TO_HAVE">Nice to have</option>
            </select>
            <button
              type="button"
              aria-label={`Remove ${skill.name}`}
              onClick={() => setSkills(skills.filter((other) => other.name !== skill.name))}
            >
              Remove
            </button>
            {skill.evidence && <blockquote className="hint">“{skill.evidence}”</blockquote>}
          </li>
        ))}
      </ul>
      <form onSubmit={addSkill}>
        <label htmlFor="new-skill">Add a skill</label>
        <input
          id="new-skill"
          list="known-skills"
          maxLength={60}
          value={newName}
          onChange={(event) => setNewName(event.target.value)}
        />
        <datalist id="known-skills">
          {knownSkills?.map((skill) => (
            <option key={skill.id} value={skill.name} />
          ))}
        </datalist>
        <button type="submit">Add</button>
      </form>
      {confirmation.isError && (
        <p role="alert">{fieldErrors(confirmation.error).skills ?? errorMessage(confirmation.error)}</p>
      )}
      <p>
        <button
          type="button"
          onClick={() => confirmation.mutate()}
          disabled={confirmation.isPending || skills.length === 0}
        >
          {confirmation.isPending ? 'Saving…' : 'Confirm and make cards'}
        </button>
      </p>
    </>
  )
}
