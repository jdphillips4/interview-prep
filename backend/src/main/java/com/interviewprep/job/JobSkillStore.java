package com.interviewprep.job;

import com.interviewprep.ai.ExtractedSkill;
import com.interviewprep.skill.SkillCatalog;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Reads and writes the job_skills table. Callers must check who owns the job first. */
@Repository
class JobSkillStore {

	private final JdbcClient jdbc;

	private final SkillCatalog catalog;

	JobSkillStore(JdbcClient jdbc, SkillCatalog catalog) {
		this.jdbc = jdbc;
		this.catalog = catalog;
	}

	/** Required skills first, then by name. */
	List<JobSkillResponse> list(long jobId) {
		return jdbc.sql("""
				SELECT s.id, s.canonical_name AS name, s.category, js.importance, js.evidence
				FROM job_skills js JOIN skills s ON s.id = js.skill_id
				WHERE js.job_id = :jobId
				ORDER BY js.importance = 'REQUIRED' DESC, s.canonical_name
				""").param("jobId", jobId).query(JobSkillResponse.class).list();
	}

	/** Two names can turn out to be one skill, such as "Postgres" and "PostgreSQL". Required wins. */
	@Transactional(propagation = Propagation.MANDATORY)
	void replace(long jobId, List<ExtractedSkill> skills) {
		jdbc.sql("DELETE FROM job_skills WHERE job_id = :jobId").param("jobId", jobId).update();
		// Always in the same order, so two workers adding the same new skills can't block each other.
		List<ExtractedSkill> sorted = skills.stream()
			.sorted(Comparator.comparing((ExtractedSkill skill) -> skill.name().toLowerCase(Locale.ROOT)))
			.toList();
		for (ExtractedSkill skill : sorted) {
			jdbc.sql("""
					INSERT INTO job_skills (job_id, skill_id, importance, evidence)
					VALUES (:jobId, :skillId, :importance, :evidence)
					ON CONFLICT (job_id, skill_id) DO UPDATE
					SET importance = excluded.importance, evidence = excluded.evidence
					WHERE job_skills.importance = 'NICE_TO_HAVE' AND excluded.importance = 'REQUIRED'
					""")
				.param("jobId", jobId)
				.param("skillId", catalog.findOrAdd(skill.name(), skill.category()))
				.param("importance", skill.importance().name())
				.param("evidence", skill.evidence())
				.update();
		}
	}

}
