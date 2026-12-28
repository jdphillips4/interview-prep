package com.interviewprep.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interviewprep.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class SkillsMigrationTests {

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void seedsCommonSkills() {
		var names = jdbc.queryForList("SELECT canonical_name FROM skills", String.class);

		assertThat(names).contains("Java", "React", "PostgreSQL");
	}

	@Test
	void rejectsDuplicateSkillNames() {
		assertThatThrownBy(() -> jdbc.update(
				"INSERT INTO skills (canonical_name, category) VALUES (?, ?)", "Java", "Language"))
			.isInstanceOf(DuplicateKeyException.class)
			.hasMessageContaining("uq_skills_canonical_name");
	}

}
