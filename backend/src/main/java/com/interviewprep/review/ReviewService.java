package com.interviewprep.review;

import com.interviewprep.common.ApiException;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewService {

	static final int SESSION_SIZE = 20;

	private final JdbcClient jdbc;

	private final Clock clock;

	ReviewService(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	/**
	 * The next cards to review: never rated first, then rated longest ago. Milestone 6 replaces this
	 * with real due dates.
	 * @param jobId only cards for this job's skills, or null for the whole deck
	 */
	@Transactional(readOnly = true)
	public List<ReviewCardResponse> due(long userId, Long jobId) {
		if (jobId != null) {
			requireOwnJob(userId, jobId);
		}
		return jdbc.sql("""
				SELECT c.id AS card_id, s.canonical_name AS skill, c.question, c.answer
				FROM user_cards uc
				JOIN cards c ON c.id = uc.card_id
				JOIN skills s ON s.id = c.skill_id
				LEFT JOIN LATERAL (
				    SELECT max(r.reviewed_at) AS last_reviewed FROM reviews r
				    WHERE r.user_id = uc.user_id AND r.card_id = uc.card_id
				) AS history ON TRUE
				WHERE uc.user_id = :userId AND c.status = 'ACTIVE'
				  AND (:jobId::bigint IS NULL
				       OR c.skill_id IN (SELECT js.skill_id FROM job_skills js WHERE js.job_id = :jobId))
				ORDER BY history.last_reviewed NULLS FIRST, uc.due_at, c.id
				LIMIT :limit
				""")
			.param("userId", userId)
			.param("jobId", jobId)
			.param("limit", SESSION_SIZE)
			.query(ReviewCardResponse.class)
			.list();
	}

	/** Saves a rating for a card in the user's own deck. */
	@Transactional
	public void submit(long userId, ReviewRequest request) {
		boolean inDeck = jdbc.sql("SELECT count(*) FROM user_cards WHERE user_id = :userId AND card_id = :cardId")
			.param("userId", userId)
			.param("cardId", request.cardId())
			.query(Integer.class)
			.single() == 1;
		if (!inDeck) {
			throw ApiException.notFound();
		}
		jdbc.sql("""
				INSERT INTO reviews (user_id, id, card_id, rating, reviewed_at)
				VALUES (:userId, :id, :cardId, :rating, :now)
				ON CONFLICT (user_id, id) DO NOTHING
				""")
			.param("userId", userId)
			.param("id", request.id())
			.param("cardId", request.cardId())
			.param("rating", request.rating().name())
			.param("now", clock.instant().atOffset(ZoneOffset.UTC))
			.update();
	}

	private void requireOwnJob(long userId, long jobId) {
		jdbc.sql("SELECT id FROM job_postings WHERE id = :jobId AND user_id = :userId")
			.param("jobId", jobId)
			.param("userId", userId)
			.query(Long.class)
			.optional()
			.orElseThrow(ApiException::notFound);
	}

}
