package com.interviewprep.card;

import com.interviewprep.ai.AiProvider.SuggestedCard;
import com.interviewprep.ai.CardGenerator;
import com.interviewprep.card.CardGenerationTask.Payload;
import com.interviewprep.common.ApiError;
import com.interviewprep.common.ApiException;
import com.interviewprep.skill.SkillCatalog;
import com.interviewprep.task.TaskQueue;
import com.interviewprep.usage.DailyLimits;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Fills users' decks with cards, reusing cards that exist and asking for the ones that don't. */
@Service
public class DeckService {

	static final int MAX_OWN_CARDS = 500;

	private final CardStore cards;

	private final TaskQueue queue;

	private final SkillCatalog skills;

	private final DailyLimits limits;

	private final JsonMapper json;

	DeckService(CardStore cards, TaskQueue queue, SkillCatalog skills, DailyLimits limits, JsonMapper json) {
		this.cards = cards;
		this.queue = queue;
		this.skills = skills;
		this.limits = limits;
		this.json = json;
	}

	/**
	 * Puts the cards for these skills in the user's deck. Skills without enough cards get a task, and
	 * its cards arrive when it finishes.
	 *
	 * The order matters. Enqueueing locks the task's row, even if someone else added it. So either
	 * the worker finishes first and we find its cards below, or it waits for us and then sees this
	 * user's job. Copying cards first would leave a gap where the user gets none.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void addSkills(long userId, List<DeckSkill> wanted) {
		if (wanted.isEmpty()) {
			return;
		}
		// Always locking in the same order means two users can't block each other forever.
		int started = 0;
		for (DeckSkill skill : wanted.stream().sorted(Comparator.comparingLong(DeckSkill::id)).toList()) {
			Payload payload = CardGenerationTask.payloadFor(userId, skill);
			if (cards.countGenerated(payload.skillId(), payload.ownerId()) < CardGenerator.MIN_CARDS
					&& queue.enqueue(CardGenerationTask.TYPE, payload.key(), json.writeValueAsString(payload))) {
				started++;
			}
		}
		// Only work this user started counts. Cards that exist or are already being made are free.
		limits.useCards(userId, started);
		cards.addToDeck(userId, wanted.stream().map(DeckSkill::id).toList());
	}

	public Map<Long, CardProgress> progress(long userId, List<DeckSkill> wanted) {
		if (wanted.isEmpty()) {
			return Map.of();
		}
		Map<Long, Integer> counts = cards.countInDeck(userId, wanted.stream().map(DeckSkill::id).toList());
		Map<String, String> tasks = queue
			.statuses(wanted.stream().map((skill) -> CardGenerationTask.payloadFor(userId, skill).key()).toList());
		Map<Long, CardProgress> progress = new HashMap<>();
		for (DeckSkill skill : wanted) {
			int count = counts.getOrDefault(skill.id(), 0);
			String task = tasks.get(CardGenerationTask.payloadFor(userId, skill).key());
			progress.put(skill.id(), new CardProgress(count, status(count, task)));
		}
		return progress;
	}

	private static CardProgress.Status status(int count, String task) {
		return switch (task) {
			case "PENDING", "RUNNING" -> CardProgress.Status.GENERATING;
			case "FAILED" -> CardProgress.Status.FAILED;
			case null, default -> (count > 0) ? CardProgress.Status.READY : CardProgress.Status.NONE;
		};
	}

	/** Saves a card the user wrote. Only they will ever see it. */
	@Transactional
	public CardResponse addOwnCard(long userId, CreateCardRequest request) {
		if (cards.countWrittenBy(userId) >= MAX_OWN_CARDS) {
			throw new ApiException(HttpStatus.CONFLICT,
					ApiError.of("card_limit_reached", "You can write up to " + MAX_OWN_CARDS + " cards."));
		}
		long skillId = skills.findOrAdd(request.skill(), "Other");
		long cardId = cards.add(skillId, userId, new SuggestedCard(request.question(), request.answer()), null)
			.orElseThrow(() -> new ApiException(HttpStatus.CONFLICT,
					ApiError.of("duplicate_card", "You already have a card with this question.")));
		cards.addToDeckById(userId, cardId);
		return new CardResponse(cardId, cards.findTopic(skillId).orElseThrow().skill(), request.question(),
				request.answer());
	}

}
