/** Names for job data in the query cache. */
export const jobsKey = ['jobs']

export function jobKey(id: string) {
  return ['jobs', id]
}
