package com.interviewprep.job;

import com.interviewprep.ai.ExtractedSkill;
import com.interviewprep.ai.ExtractedSkill.Importance;
import com.interviewprep.skill.SkillCatalog;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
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
	List<JobSkill> list(long jobId) {
		return jdbc.sql("""
				SELECT s.id, s.canonical_name AS name, s.category, s.verified, js.importance, js.evidence
				FROM job_skills js JOIN skills s ON s.id = js.skill_id
				WHERE js.job_id = :jobId
				ORDER BY js.importance = 'REQUIRED' DESC, s.canonical_name
				""").param("jobId", jobId).query(JobSkill.class).list();
	}

	/**
	 * Saves the user's version of the list. Skills the AI found keep their quote, and skills the user
	 * added have none.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	void confirm(long jobId, List<ConfirmSkillsRequest.Skill> skills) {
		Map<String, ConfirmSkillsRequest.Skill> byName = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
		skills.forEach((skill) -> byName.merge(skill.name(), skill, JobSkillStore::moreImportant));
		Map<Long, Importance> bySkill = new TreeMap<>();
		byName.values()
			.forEach((skill) -> bySkill.merge(catalog.findOrAdd(skill.name(), "Other"), skill.importance(),
					(a, b) -> (a == Importance.REQUIRED) ? a : b));
		jdbc.sql("DELETE FROM job_skills WHERE job_id = :jobId AND skill_id NOT IN (:keep)")
			.param("jobId", jobId)
			.param("keep", bySkill.keySet())
			.update();
		bySkill.forEach((skillId, importance) -> jdbc.sql("""
				INSERT INTO job_skills (job_id, skill_id, importance) VALUES (:jobId, :skillId, :importance)
				ON CONFLICT (job_id, skill_id) DO UPDATE SET importance = excluded.importance
				""")
			.param("jobId", jobId)
			.param("skillId", skillId)
			.param("importance", importance.name())
			.update());
	}

	private static ConfirmSkillsRequest.Skill moreImportant(ConfirmSkillsRequest.Skill a,
			ConfirmSkillsRequest.Skill b) {
		return (a.importance() == Importance.REQUIRED) ? a : b;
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
