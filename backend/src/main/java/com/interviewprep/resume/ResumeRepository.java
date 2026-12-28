package com.interviewprep.resume;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Like JobRepository, this has no method that skips the user's id. */
public interface ResumeRepository extends Repository<Resume, Long> {

	Optional<Resume> findByUserId(Long userId);

	/**
	 * Inserts the resume, or replaces the one that's there. As a single statement, two saves at the
	 * same moment can't both try to insert.
	 */
	@Modifying
	@Query(nativeQuery = true, value = """
			INSERT INTO resumes (user_id, content, updated_at)
			VALUES (:userId, :content, :updatedAt)
			ON CONFLICT (user_id) DO UPDATE
			SET content = excluded.content, updated_at = excluded.updated_at
			""")
	void upsert(Long userId, String content, Instant updatedAt);

	void deleteByUserId(Long userId);

}
