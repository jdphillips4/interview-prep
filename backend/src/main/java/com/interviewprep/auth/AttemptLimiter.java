package com.interviewprep.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Allows a fixed number of attempts per key in each time window. Counts live in memory, so they
 * reset on restart and aren't shared between servers.
 */
class AttemptLimiter {

	private record Window(Instant endsAt, int attempts) {
	}

	private final int maxAttempts;

	private final Duration length;

	private final Clock clock;

	private final Map<String, Window> windows = new ConcurrentHashMap<>();

	private volatile Instant nextCleanup;

	AttemptLimiter(int maxAttempts, Duration length, Clock clock) {
		this.maxAttempts = maxAttempts;
		this.length = length;
		this.clock = clock;
		this.nextCleanup = clock.instant().plus(length);
	}

	/**
	 * Counts an attempt and says whether it is allowed. Counting before the password check means
	 * many requests sent at once can't slip past the limit.
	 */
	boolean tryAcquire(String key) {
		Instant now = clock.instant();
		removeExpired(now);
		Window updated = windows.compute(key, (k, window) -> {
			if (window == null || !now.isBefore(window.endsAt())) {
				return new Window(now.plus(length), 1);
			}
			// Stop counting just past the limit, so the number can't overflow.
			return new Window(window.endsAt(), Math.min(window.attempts() + 1, maxAttempts + 1));
		});
		return updated.attempts() <= maxAttempts;
	}

	void reset(String key) {
		windows.remove(key);
	}

	void clear() {
		windows.clear();
	}

	int size() {
		return windows.size();
	}

	private void removeExpired(Instant now) {
		if (now.isBefore(nextCleanup)) {
			return;
		}
		nextCleanup = now.plus(length);
		windows.values().removeIf((window) -> !now.isBefore(window.endsAt()));
	}

}
