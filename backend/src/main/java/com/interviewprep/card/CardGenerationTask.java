package com.interviewprep.card;

import com.interviewprep.ai.AiProvider.CardTopic;
import com.interviewprep.ai.CardGenerator;
import com.interviewprep.ai.CardGenerator.GeneratedCards;
import com.interviewprep.task.Task;
import com.interviewprep.task.TaskHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** The background task that writes the cards for one skill. */
@Component
class CardGenerationTask implements TaskHandler {

	static final String TYPE = "generate_cards";

	/** @param ownerId who the cards are for, or null to share them */
	record Payload(long skillId, Long ownerId) {

		/** Everyone who needs the same shared cards gets the same key, so the work happens once. */
		String key() {
			return TYPE + ":skill:" + skillId + ((ownerId == null) ? "" : ":user:" + ownerId);
		}

	}

	private final CardStore cards;

	private final CardGenerator generator;

	private final JsonMapper json;

	CardGenerationTask(CardStore cards, CardGenerator generator, JsonMapper json) {
		this.cards = cards;
		this.generator = generator;
		this.json = json;
	}

	static Payload payloadFor(long userId, DeckSkill skill) {
		return new Payload(skill.id(), skill.verified() ? null : userId);
	}

	@Override
	public String type() {
		return TYPE;
	}

	@Override
	public Runnable work(Task task) {
		Payload payload = json.readValue(task.payload(), Payload.class);
		CardTopic topic = cards.findTopic(payload.skillId()).orElseThrow();
		GeneratedCards generated = generator.generate(topic);
		return () -> {
			if (payload.ownerId() != null && !cards.lockUser(payload.ownerId())) {
				return; // The account was deleted, so nobody needs these cards.
			}
			generated.cards()
				.forEach((card) -> cards.add(payload.skillId(), payload.ownerId(), card, generated.version()));
			cards.addToWaitingDecks(payload.skillId());
		};
	}

	/** Nothing to undo. The job page sees the failed task and offers a retry. */
	@Override
	public void onFailed(Task task) {
	}

}
