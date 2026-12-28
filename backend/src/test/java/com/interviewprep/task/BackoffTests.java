package com.interviewprep.task;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class BackoffTests {

	private static final double ALMOST_ONE = 0.999999;

	@Test
	void doublesAfterEachFailure() {
		assertThat(Backoff.delay(1, ALMOST_ONE)).isBetween(Duration.ofMillis(4990), Duration.ofSeconds(5));
		assertThat(Backoff.delay(2, ALMOST_ONE)).isBetween(Duration.ofMillis(9990), Duration.ofSeconds(10));
		assertThat(Backoff.delay(4, ALMOST_ONE)).isBetween(Duration.ofMillis(39990), Duration.ofSeconds(40));
	}

	@Test
	void neverWaitsLessThanHalf() {
		assertThat(Backoff.delay(1, 0)).isEqualTo(Duration.ofMillis(2500));
	}

	@Test
	void stopsGrowingAtFiveMinutes() {
		assertThat(Backoff.delay(1000, ALMOST_ONE)).isLessThanOrEqualTo(Duration.ofMinutes(5));
		assertThat(Backoff.delay(1000, 0)).isEqualTo(Duration.ofSeconds(150));
	}

}
