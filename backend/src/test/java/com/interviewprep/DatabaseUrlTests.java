package com.interviewprep;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class DatabaseUrlTests {

	@Test
	void splitsTheAddress() {
		assertThat(DatabaseUrl.toSettings("postgresql://ana:s%40f+e:x@db-host:6000/prep")).isEqualTo(Map.of("DB_HOST",
				"db-host", "DB_PORT", 6000, "DB_NAME", "prep", "DB_USER", "ana", "DB_PASSWORD", "s@f+e:x"));
	}

	@Test
	void usesTheStandardPortWhenThereIsNone() {
		assertThat(DatabaseUrl.toSettings("postgresql://ana:pw@db-host/prep")).containsEntry("DB_PORT", 5432);
	}

	@Test
	void changesNothingWithoutAnAddress() {
		assertThat(DatabaseUrl.toSettings(null)).isEmpty();
		assertThat(DatabaseUrl.toSettings(" ")).isEmpty();
	}

	@Test
	void neverRepeatsThePasswordInAnError() {
		assertThatThrownBy(() -> DatabaseUrl.toSettings("postgresql://ana:hunter2 oops@db-host/prep"))
			.isInstanceOf(IllegalArgumentException.class)
			.hasNoCause()
			.hasMessageNotContaining("hunter2");
	}

}
