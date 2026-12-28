package com.interviewprep.task;

import java.time.OffsetDateTime;

/**
 * A task this worker has claimed.
 * @param lockedUntil when the claim ends. It also proves which claim this is: if another worker
 * takes over, the value in the database changes, and this worker's results are refused.
 */
public record Task(long id, String type, String payload, int attempts, OffsetDateTime lockedUntil) {
}
