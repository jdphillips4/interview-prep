package com.interviewprep.skill;

import java.util.Locale;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Turns the many ways of writing a skill into one row in the skills table. */
@Repository
public class SkillCatalog {

	private final JdbcClient jdbc;

	SkillCatalog(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Finds a skill by name or alias, ignoring case. Adds it as unverified if we don't have it. */
	@Transactional(propagation = Propagation.MANDATORY)
	public long findOrAdd(String name, String category) {
		return find(name).orElseGet(() -> {
			// Another worker may add the same skill right now. If so, this does nothing and we use theirs.
			jdbc.sql("""
					INSERT INTO skills (canonical_name, category, verified) VALUES (:name, :category, FALSE)
					ON CONFLICT DO NOTHING
					""").param("name", name).param("category", category).update();
			return find(name).orElseThrow();
		});
	}

	private Optional<Long> find(String name) {
		return jdbc.sql("""
				SELECT id FROM skills WHERE lower(canonical_name) = lower(:name)
				UNION ALL
				SELECT skill_id FROM skill_aliases WHERE alias = :lowercase
				LIMIT 1
				""")
			.param("name", name)
			.param("lowercase", name.toLowerCase(Locale.ROOT))
			.query(Long.class)
			.optional();
	}

}
