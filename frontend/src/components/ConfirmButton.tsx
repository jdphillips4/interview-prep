import { useState } from 'react'

interface ConfirmButtonProps {
  label: string
  question: string
  confirmLabel: string
  onConfirm: () => void
  disabled?: boolean
}

/** A button for things that can't be undone. It asks first, then acts. */
export function ConfirmButton({ label, question, confirmLabel, onConfirm, disabled }: ConfirmButtonProps) {
  const [asking, setAsking] = useState(false)

  if (!asking) {
    return (
      <button type="button" onClick={() => setAsking(true)} disabled={disabled}>
        {label}
      </button>
    )
  }

  return (
    <div role="group" aria-label={question} className="confirm">
      <span>{question}</span>
      <button
        type="button"
        onClick={() => {
          setAsking(false)
          onConfirm()
        }}
      >
        {confirmLabel}
      </button>
      {/* Focus starts on the safe choice. */}
      <button type="button" autoFocus onClick={() => setAsking(false)}>
        Cancel
      </button>
    </div>
  )
}
