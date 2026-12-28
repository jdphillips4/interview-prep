package com.interviewprep.ai;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Finds a few well-known skills by keyword. Free, instant and predictable, so tests use it. */
@Component
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "fake")
class FakeAiProvider implements AiProvider {

	private static final List<String> KEYWORDS = List.of("Java", "JavaScript", "TypeScript", "Python", "SQL", "React",
			"Spring Boot", "PostgreSQL", "Postgres", "Docker", "Kubernetes", "AWS", "Git");

	private final Duration delay;

	FakeAiProvider(@Value("${app.ai.fake.delay}") Duration delay) {
		this.delay = delay;
	}

	@Override
	public Answer<List<SuggestedSkill>> extractSkills(String title, String description) {
		pause();
		List<SuggestedSkill> skills = new ArrayList<>();
		for (String line : (title + "\n" + description).lines().map(String::strip).toList()) {
			String lower = line.toLowerCase(Locale.ROOT);
			boolean optional = lower.contains("nice to have") || lower.contains("preferred") || lower.contains("bonus");
			for (String keyword : KEYWORDS) {
				if (Pattern.compile("(?i)\\b" + Pattern.quote(keyword) + "\\b").matcher(line).find()) {
					skills.add(new SuggestedSkill(keyword, "Other", optional ? "NICE_TO_HAVE" : "REQUIRED",
							(line.length() <= 300) ? line : keyword));
				}
			}
		}
		return new Answer<>(skills, "fake", 0, 0);
	}

	@Override
	public Answer<List<SuggestedCard>> generateCards(CardTopic topic) {
		pause();
		String skill = topic.skill();
		return new Answer<>(List.of(new SuggestedCard("What is " + skill + "?", "A sample answer about " + skill + "."),
				new SuggestedCard("When would you choose " + skill + "?", "A sample answer about when to use " + skill + "."),
				new SuggestedCard("What is a common mistake with " + skill + "?", "A sample answer about a mistake."),
				new SuggestedCard("How would you explain " + skill + " to a teammate?", "A sample explanation."),
				new SuggestedCard("What are the tradeoffs of " + skill + "?", "A sample answer about tradeoffs.")), "fake",
				0, 0);
	}

	private void pause() {
		try {
			Thread.sleep(delay);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw AiException.unavailable(ex);
		}
	}

}
