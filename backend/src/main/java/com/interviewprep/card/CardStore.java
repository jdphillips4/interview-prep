package com.interviewprep.card;

import com.interviewprep.ai.AiProvider.CardTopic;
import com.interviewprep.ai.AiProvider.SuggestedCard;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Reads and writes cards and each user's deck. An ownerId of null means shared cards. */
@Repository
class CardStore {

	/** The only level for now. */
	static final String DIFFICULTY = "MEDIUM";

	private final JdbcClient jdbc;

	private final Clock clock;

	CardStore(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	Optional<CardTopic> findTopic(long skillId) {
		return jdbc.sql("SELECT canonical_name, category FROM skills WHERE id = :id")
			.param("id", skillId)
			.query((row, number) -> new CardTopic(row.getString(1), row.getString(2), DIFFICULTY))
			.optional();
	}

	/** Counts cards the AI wrote. Cards people wrote themselves don't replace those. */
	int countGenerated(long skillId, Long ownerId) {
		return jdbc.sql("""
				SELECT count(*) FROM cards
				WHERE skill_id = :skillId AND owner_id IS NOT DISTINCT FROM :ownerId::bigint
				  AND difficulty = :difficulty AND status = 'ACTIVE' AND generator_version IS NOT NULL
				""")
			.param("skillId", skillId)
			.param("ownerId", ownerId)
			.param("difficulty", DIFFICULTY)
			.query(Integer.class)
			.single();
	}

	/** Locks the user's row, so the account can't be deleted until this transaction ends. */
	@Transactional(propagation = Propagation.MANDATORY)
	boolean lockUser(long userId) {
		return jdbc.sql("SELECT id FROM users WHERE id = :id FOR KEY SHARE")
			.param("id", userId)
			.query(Long.class)
			.optional()
			.isPresent();
	}

	/** Returns the new card's id, or nothing if the same question already exists. */
	@Transactional(propagation = Propagation.MANDATORY)
	Optional<Long> add(long skillId, Long ownerId, SuggestedCard card, String generatorVersion) {
		return jdbc.sql("""
				INSERT INTO cards (skill_id, owner_id, question, answer, difficulty, generator_version, created_at)
				VALUES (:skillId, :ownerId, :question, :answer, :difficulty, :version, :now)
				ON CONFLICT DO NOTHING
				RETURNING id
				""")
			.param("skillId", skillId)
			.param("ownerId", ownerId)
			.param("question", card.question())
			.param("answer", card.answer())
			.param("difficulty", DIFFICULTY)
			.param("version", generatorVersion)
			.param("now", now())
			.query(Long.class)
			.optional();
	}

	/** Puts every card this user may see for these skills in their deck. Cards already there stay as they are. */
	@Transactional(propagation = Propagation.MANDATORY)
	void addToDeck(long userId, Collection<Long> skillIds) {
		jdbc.sql("""
				INSERT INTO user_cards (user_id, card_id, due_at)
				SELECT :userId, c.id, :now FROM cards c
				WHERE c.skill_id IN (:skillIds) AND c.status = 'ACTIVE'
				  AND (c.owner_id IS NULL OR c.owner_id = :userId)
				ON CONFLICT DO NOTHING
				""").param("userId", userId).param("skillIds", skillIds).param("now", now()).update();
	}

	@Transactional(propagation = Propagation.MANDATORY)
	void addToDeckById(long userId, long cardId) {
		jdbc.sql("INSERT INTO user_cards (user_id, card_id, due_at) VALUES (:userId, :cardId, :now)")
			.param("userId", userId)
			.param("cardId", cardId)
			.param("now", now())
			.update();
	}

	/** Gives a skill's new cards to everyone with a ready job that asks for it. */
	@Transactional(propagation = Propagation.MANDATORY)
	void addToWaitingDecks(long skillId) {
		jdbc.sql("""
				INSERT INTO user_cards (user_id, card_id, due_at)
				SELECT DISTINCT j.user_id, c.id, :now::timestamptz
				FROM cards c
				JOIN job_skills js ON js.skill_id = c.skill_id
				JOIN job_postings j ON j.id = js.job_id AND j.status = 'READY'
				WHERE c.skill_id = :skillId AND c.status = 'ACTIVE'
				  AND (c.owner_id IS NULL OR c.owner_id = j.user_id)
				ON CONFLICT DO NOTHING
				""").param("skillId", skillId).param("now", now()).update();
	}

	/** How many active cards the user has for each skill. Skills without any are left out. */
	Map<Long, Integer> countInDeck(long userId, Collection<Long> skillIds) {
		Map<Long, Integer> counts = new HashMap<>();
		jdbc.sql("""
				SELECT c.skill_id, count(*) FROM user_cards uc JOIN cards c ON c.id = uc.card_id
				WHERE uc.user_id = :userId AND c.skill_id IN (:skillIds) AND c.status = 'ACTIVE'
				GROUP BY c.skill_id
				""")
			.param("userId", userId)
			.param("skillIds", List.copyOf(skillIds))
			.query((RowCallbackHandler) (row) -> counts.put(row.getLong(1), row.getInt(2)));
		return counts;
	}

	int countWrittenBy(long userId) {
		return jdbc.sql("SELECT count(*) FROM cards WHERE owner_id = :userId AND generator_version IS NULL")
			.param("userId", userId)
			.query(Integer.class)
			.single();
	}

	private OffsetDateTime now() {
		return clock.instant().atOffset(ZoneOffset.UTC);
	}

}
