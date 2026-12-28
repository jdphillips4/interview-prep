/** How often to check on a job that's still processing, in milliseconds. */
export const pollInterval = 2000

/** Names for job data in the query cache. */
export const jobsKey = ['jobs']

export function jobKey(id: string) {
  return ['jobs', id]
}
