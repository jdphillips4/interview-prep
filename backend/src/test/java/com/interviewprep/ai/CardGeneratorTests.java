package com.interviewprep.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interviewprep.ai.AiProvider.Answer;
import com.interviewprep.ai.AiProvider.CardTopic;
import com.interviewprep.ai.AiProvider.SuggestedCard;
import com.interviewprep.ai.AiProvider.SuggestedSkill;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Checks what we keep from an AI answer. No AI is involved. */
class CardGeneratorTests {

	@Test
	void keepsGoodCardsAndTrimsThem() {
		assertThat(CardGenerator.validate(List.of(card("  What is Java?\n", " A language. "))))
			.containsExactly(card("What is Java?", "A language."));
	}

	@Test
	void dropsEmptyAndOverlongCards() {
		assertThat(CardGenerator.validate(Arrays.asList(null, card(null, "a"), card("q", null), card(" ", "a"),
				card("q", "\0"), card("q".repeat(301), "a"), card("q", "a".repeat(1001))))).isEmpty();
	}

	@Test
	void dropsARepeatedQuestionEvenIfWrittenDifferently() {
		assertThat(CardGenerator.validate(
				List.of(card("What is a JOIN?", "First."), card("what is a  join", "Second."))))
			.containsExactly(card("What is a JOIN?", "First."));
	}

	@Test
	void keepsQuestionsThatDifferOnlyBySymbolsInAName() {
		assertThat(CardGenerator.validate(
				List.of(card("What is C?", "1"), card("What is C++?", "2"), card("What is C#?", "3")))).hasSize(3);
	}

	@Test
	void dropsAnAnswerThatOnlyRepeatsTheQuestion() {
		assertThat(CardGenerator.validate(List.of(card("What is Java?", "What is Java")))).isEmpty();
	}

	@Test
	void keepsAtMostEight() {
		var many = IntStream.range(0, 20).mapToObj((i) -> card("Question " + i, "Answer")).toList();

		assertThat(CardGenerator.validate(many)).hasSize(CardGenerator.MAX_CARDS);
	}

	@Test
	void asksAgainWhenTooFewCardsAreGood() {
		var generator = new CardGenerator(answering(card("One?", "1"), card("Two?", "2"), card("", "")));

		assertThatThrownBy(() -> generator.generate(new CardTopic("Java", "Language", "MEDIUM")))
			.isInstanceOfSatisfying(AiException.class, (ex) -> assertThat(ex.isRetryable()).isTrue());
	}

	@Test
	void recordsWhichPromptAndModelWroteTheCards() {
		var generator = new CardGenerator(answering(card("One?", "1"), card("Two?", "2"), card("Three?", "3")));

		assertThat(generator.generate(new CardTopic("Java", "Language", "MEDIUM")).version())
			.isEqualTo("cards-v1/test-model");
	}

	private static SuggestedCard card(String question, String answer) {
		return new SuggestedCard(question, answer);
	}

	private static AiProvider answering(SuggestedCard... cards) {
		return new AiProvider() {
			@Override
			public Answer<List<SuggestedSkill>> extractSkills(String title, String description) {
				throw new UnsupportedOperationException();
			}

			@Override
			public Answer<List<SuggestedCard>> generateCards(CardTopic topic) {
				return new Answer<>(List.of(cards), "test-model", 1, 1);
			}
		};
	}

}
