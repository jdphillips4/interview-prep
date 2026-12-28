package com.interviewprep.task;

import java.time.Duration;

/** How long to wait before trying a failed task again. */
final class Backoff {

	private static final Duration FIRST = Duration.ofSeconds(5);

	private static final Duration LONGEST = Duration.ofMinutes(5);

	private Backoff() {
	}

	/**
	 * Doubles the wait after each failure: about 5, 10, 20, then 40 seconds. A random part of up to
	 * half keeps tasks that failed together from all retrying together.
	 * @param failures how many attempts have failed so far, starting at 1
	 * @param random a number from 0 up to 1
	 */
	static Duration delay(int failures, double random) {
		long doubled = FIRST.toMillis() << Math.min(failures - 1, 20);
		long full = Math.min(doubled, LONGEST.toMillis());
		return Duration.ofMillis(full / 2 + (long) (full / 2 * random));
	}

}
