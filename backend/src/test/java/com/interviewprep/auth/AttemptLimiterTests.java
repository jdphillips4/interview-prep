package com.interviewprep.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class AttemptLimiterTests {

	private final TestClock clock = new TestClock();

	private final AttemptLimiter limiter = new AttemptLimiter(3, Duration.ofMinutes(15), clock);

	@Test
	void blocksAttemptsPastTheLimit() {
		assertThat(limiter.tryAcquire("a")).isTrue();
		assertThat(limiter.tryAcquire("a")).isTrue();
		assertThat(limiter.tryAcquire("a")).isTrue();
		assertThat(limiter.tryAcquire("a")).isFalse();
	}

	@Test
	void countsEachKeySeparately() {
		IntStream.range(0, 4).forEach((i) -> limiter.tryAcquire("a"));

		assertThat(limiter.tryAcquire("b")).isTrue();
	}

	@Test
	void allowsAttemptsAgainWhenTheWindowEnds() {
		IntStream.range(0, 4).forEach((i) -> limiter.tryAcquire("a"));

		clock.advance(Duration.ofMinutes(15).minusSeconds(1));
		assertThat(limiter.tryAcquire("a")).isFalse();
		clock.advance(Duration.ofSeconds(1));
		assertThat(limiter.tryAcquire("a")).isTrue();
	}

	@Test
	void resetClearsOneKey() {
		IntStream.range(0, 4).forEach((i) -> limiter.tryAcquire("a"));

		limiter.reset("a");

		assertThat(limiter.tryAcquire("a")).isTrue();
	}

	@Test
	void forgetsExpiredKeys() {
		IntStream.range(0, 100).forEach((i) -> limiter.tryAcquire("key" + i));

		clock.advance(Duration.ofMinutes(16));
		limiter.tryAcquire("new");

		assertThat(limiter.size()).isEqualTo(1);
	}

	@Test
	void holdsTheLimitWhenAttemptsArriveTogether() {
		AtomicInteger allowed = new AtomicInteger();

		IntStream.range(0, 200).parallel().forEach((i) -> {
			if (limiter.tryAcquire("a")) {
				allowed.incrementAndGet();
			}
		});

		assertThat(allowed).hasValue(3);
	}

	private static final class TestClock extends Clock {

		private Instant now = Instant.parse("2026-01-01T00:00:00Z");

		void advance(Duration duration) {
			now = now.plus(duration);
		}

		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

	}

}
