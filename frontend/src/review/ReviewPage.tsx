import { useMutation, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { fetchDueCards, submitReview } from '../api/reviews'
import type { Review } from '../api/reviews'
import { errorMessage } from '../components/errors'
import { ReviewCard } from './ReviewCard'

/** Runs one study session: loads a batch of cards and shows them one at a time. */
export function ReviewPage() {
  const [searchParams] = useSearchParams()
  const jobId = searchParams.get('jobId')

  // The key starts a new session when switching between one job and the whole deck.
  return <ReviewSession key={jobId} jobId={jobId} />
}

function ReviewSession({ jobId }: { jobId: string | null }) {
  const [position, setPosition] = useState(0)
  const { data: cards, isError, isFetching, refetch } = useQuery({
    queryKey: ['review', jobId],
    queryFn: () => fetchDueCards(jobId),
    // Keep the same cards for the whole session, and load new ones for the next session.
    staleTime: Infinity,
    gcTime: 0,
  })
  const saving = useMutation({
    mutationFn: ({ review }: { review: Review; next: number }) => submitReview(review),
    // "Go to card 3" instead of "go forward one", so a double click can't skip a card.
    onSuccess: (_, { next }) => setPosition(next),
  })

  async function startNextSession() {
    await refetch()
    setPosition(0)
  }

  if (cards === undefined) {
    return isError ? (
      <p role="alert">We couldn't load your cards. Refresh the page to try again.</p>
    ) : (
      <p role="status">Loading cards…</p>
    )
  }

  const card = cards[position]

  return (
    <section>
      <h2>Review</h2>
      {cards.length === 0 && (
        <p>
          No cards yet. <Link to="/">Add a job</Link> and confirm its skills to get some.
        </p>
      )}
      {cards.length > 0 && card === undefined && (
        <>
          <p role="status">
            Done! You reviewed {cards.length} {cards.length === 1 ? 'card' : 'cards'}.
          </p>
          <button type="button" onClick={() => void startNextSession()} disabled={isFetching}>
            Keep going
          </button>
        </>
      )}
      {card !== undefined && (
        <>
          <p className="hint">
            Card {position + 1} of {cards.length}
          </p>
          <ReviewCard
            key={card.cardId}
            card={card}
            isSaving={saving.isPending}
            onRate={(review) => saving.mutate({ review, next: position + 1 })}
          />
          {saving.isError && <p role="alert">{errorMessage(saving.error)} Choose your rating again.</p>}
        </>
      )}
      <p>
        <Link to="/cards/new">Write your own card</Link>
      </p>
    </section>
  )
}
