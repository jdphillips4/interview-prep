package com.interviewprep.ai;

import java.util.List;

/** An AI we can ask. The rest of the app doesn't know which one is behind this. */
public interface AiProvider {

	/** The answer is unchecked. Use SkillExtractor, which validates it. */
	Answer<List<SuggestedSkill>> extractSkills(String title, String description);

	/** What the AI said, and what it cost. */
	record Answer<T>(T content, String model, int inputTokens, int outputTokens) {
	}

	/** A skill as the AI wrote it. Any field may be missing or wrong. */
	record SuggestedSkill(String name, String category, String importance, String evidence) {
	}

}
