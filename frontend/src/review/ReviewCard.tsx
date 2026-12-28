import { useState } from 'react'
import type { Rating, Review, ReviewItem } from '../api/reviews'

const ratings: { value: Rating; label: string }[] = [
  { value: 'AGAIN', label: 'Again' },
  { value: 'HARD', label: 'Hard' },
  { value: 'GOOD', label: 'Good' },
  { value: 'EASY', label: 'Easy' },
]

/** Moves focus to an element when it appears. Without this, focus is lost when a button goes away. */
function focusOnAppear(element: HTMLElement | null) {
  element?.focus()
}

interface ReviewCardProps {
  card: ReviewItem
  onRate: (review: Review) => void
  isSaving: boolean
}

/**
 * One flashcard: the question first, then the answer with four ratings.
 * The parent must give each card its own key, so every card starts hidden with a new review id.
 */
export function ReviewCard({ card, onRate, isSaving }: ReviewCardProps) {
  const [isRevealed, setIsRevealed] = useState(false)
  // Made once per card shown. A double click or a retry sends the same id, so it's saved once.
  const [reviewId] = useState(() => crypto.randomUUID())

  return (
    <article className="review-card">
      <p className="hint">{card.skill}</p>
      <h3 tabIndex={-1} ref={focusOnAppear}>
        {card.question}
      </h3>
      {isRevealed ? (
        <>
          <p className="pasted" tabIndex={-1} ref={focusOnAppear}>
            {card.answer}
          </p>
          <div className="ratings" role="group" aria-label="How well did you know it?">
            {ratings.map(({ value, label }) => (
              <button
                key={value}
                type="button"
                disabled={isSaving}
                onClick={() => onRate({ id: reviewId, cardId: card.cardId, rating: value })}
              >
                {label}
              </button>
            ))}
          </div>
        </>
      ) : (
        <button type="button" onClick={() => setIsRevealed(true)}>
          Show answer
        </button>
      )}
    </article>
  )
}
