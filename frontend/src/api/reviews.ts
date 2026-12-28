import { apiGet, apiSend } from './client'

/** Matches ReviewCardResponse in the backend. */
export interface ReviewItem {
  cardId: number
  skill: string
  question: string
  answer: string
}

export type Rating = 'AGAIN' | 'HARD' | 'GOOD' | 'EASY'

export interface Review {
  /** Made in the browser. Sending the same id again changes nothing. */
  id: string
  cardId: number
  rating: Rating
}

/** @param jobId only this job's skills, or null for the whole deck */
export function fetchDueCards(jobId: string | null): Promise<ReviewItem[]> {
  return apiGet<ReviewItem[]>(jobId ? `/api/reviews/due?jobId=${encodeURIComponent(jobId)}` : '/api/reviews/due')
}

export async function submitReview(review: Review): Promise<void> {
  await apiSend('POST', '/api/reviews', review)
}

export interface NewCard {
  skill: string
  question: string
  answer: string
}

export async function createCard(card: NewCard): Promise<void> {
  await apiSend('POST', '/api/cards', card)
}
