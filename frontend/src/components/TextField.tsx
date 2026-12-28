interface TextFieldProps {
  id: string
  label: string
  value: string
  onChange: (value: string) => void
  error?: string
  hint?: string
  type?: 'text' | 'email' | 'password'
  autoComplete?: string
  /** Shows a large box for pasted text. */
  multiline?: boolean
}

/** A labeled input with its hint or error, connected so screen readers announce them together. */
export function TextField({
  id,
  label,
  value,
  onChange,
  error,
  hint,
  type = 'text',
  autoComplete,
  multiline = false,
}: TextFieldProps) {
  const noteId = `${id}-note`
  const shared = {
    id,
    value,
    autoComplete,
    'aria-invalid': error !== undefined,
    'aria-describedby': error || hint ? noteId : undefined,
  }

  return (
    <>
      <label htmlFor={id}>{label}</label>
      {multiline ? (
        <textarea {...shared} rows={14} onChange={(event) => onChange(event.target.value)} />
      ) : (
        <input {...shared} type={type} onChange={(event) => onChange(event.target.value)} />
      )}
      {(error || hint) && (
        <p id={noteId} className={error ? 'field-error' : 'hint'}>
          {error ?? hint}
        </p>
      )}
    </>
  )
}
