package com.interviewprep.ai;

import com.interviewprep.ai.AiProvider.Answer;
import com.interviewprep.ai.AiProvider.CardTopic;
import com.interviewprep.ai.AiProvider.SuggestedCard;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Asks the AI for flashcards about a skill, and keeps only the ones that pass our checks. */
@Service
public class CardGenerator {

	/** Fewer good cards than this isn't worth studying, so we ask again. */
	public static final int MIN_CARDS = 3;

	static final int MAX_CARDS = 8;

	static final int MAX_QUESTION_LENGTH = 300;

	static final int MAX_ANSWER_LENGTH = 1000;

	private static final Logger log = LoggerFactory.getLogger(CardGenerator.class);

	private final AiProvider ai;

	CardGenerator(AiProvider ai) {
		this.ai = ai;
	}

	/** @param version which prompt and model wrote the cards */
	public record GeneratedCards(List<SuggestedCard> cards, String version) {
	}

	/** Takes only a topic, so there is no way to pass in job or resume text. */
	@Transactional(propagation = Propagation.NEVER)
	public GeneratedCards generate(CardTopic topic) {
		long start = System.nanoTime();
		Answer<List<SuggestedCard>> answer = ai.generateCards(topic);
		List<SuggestedCard> valid = validate(answer.content());
		log.info("AI call: purpose=generate_cards model={} inputTokens={} outputTokens={} ms={} suggested={} kept={}",
				answer.model(), answer.inputTokens(), answer.outputTokens(), (System.nanoTime() - start) / 1_000_000,
				answer.content().size(), valid.size());
		if (valid.size() < MIN_CARDS) {
			throw AiException.badOutput();
		}
		return new GeneratedCards(valid, CardPrompt.VERSION + "/" + answer.model());
	}

	/** Drops cards that are empty, too long, repeat a question, or answer with the question. */
	static List<SuggestedCard> validate(List<SuggestedCard> suggestions) {
		List<SuggestedCard> valid = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		for (SuggestedCard suggestion : suggestions) {
			if (suggestion == null || suggestion.question() == null || suggestion.answer() == null) {
				continue;
			}
			String question = clean(suggestion.question());
			String answer = clean(suggestion.answer());
			boolean fits = !question.isEmpty() && question.length() <= MAX_QUESTION_LENGTH && !answer.isEmpty()
					&& answer.length() <= MAX_ANSWER_LENGTH;
			if (fits && !simplified(question).equals(simplified(answer)) && seen.add(simplified(question))
					&& valid.size() < MAX_CARDS) {
				valid.add(new SuggestedCard(question, answer));
			}
		}
		return valid;
	}

	private static String clean(String text) {
		return text.replace("\0", "").strip();
	}

	/** Ignores case, spacing and punctuation. Keeps + and #, so C, C++ and C# stay different. */
	private static String simplified(String text) {
		return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}+#]+", " ").strip();
	}

}
