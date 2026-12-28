package com.interviewprep.ai;

import com.interviewprep.ai.AiProvider.SuggestedCard;
import com.interviewprep.ai.AiProvider.SuggestedSkill;
import java.util.List;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Reads the JSON that a real AI wrote. */
final class AnswerParser {

	private final JsonMapper json;

	AnswerParser(JsonMapper json) {
		this.json = json;
	}

	List<SuggestedSkill> skills(String text) {
		return required(parse(text, SkillPrompt.SkillAnswer.class).skills());
	}

	List<SuggestedCard> cards(String text) {
		return required(parse(text, CardPrompt.CardAnswer.class).cards());
	}

	<T> T parse(String text, Class<T> type) {
		try {
			return required((text == null) ? null : json.readValue(text, type));
		}
		catch (JacksonException ex) {
			// Not passing on the cause, because its message can quote the text.
			throw AiException.badOutput();
		}
	}

	private static <T> T required(T value) {
		if (value == null) {
			throw AiException.badOutput();
		}
		return value;
	}

}
