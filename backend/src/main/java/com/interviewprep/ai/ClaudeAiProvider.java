package com.interviewprep.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.JsonOutputFormat;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.OutputConfig.Effort;
import com.anthropic.models.messages.StopReason;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Uses Claude, Anthropic's hosted AI. Every call costs money. */
@Component
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "claude")
class ClaudeAiProvider implements AiProvider {

	/** The model's thinking counts too, so this is well above the length of an answer. */
	private static final long MAX_ANSWER_TOKENS = 8000;

	private final AnthropicClient client;

	private final AnswerParser answers;

	private final JsonMapper json;

	private final String model;

	ClaudeAiProvider(JsonMapper json, @Value("${app.ai.claude.url}") String url,
			@Value("${app.ai.claude.api-key}") String apiKey, @Value("${app.ai.claude.model}") String model,
			@Value("${app.ai.timeout}") Duration timeout) {
		if (apiKey.isBlank()) {
			throw new IllegalStateException("Set ANTHROPIC_API_KEY to use AI_PROVIDER=claude.");
		}
		this.client = AnthropicOkHttpClient.builder()
			.baseUrl(url)
			.apiKey(apiKey)
			.timeout(timeout)
			// Our task queue does the retrying. Doing it here too would outlast the task's lock.
			.maxRetries(0)
			.build();
		this.answers = new AnswerParser(json);
		this.json = json;
		this.model = model;
	}

	@Override
	public Answer<List<SuggestedSkill>> extractSkills(String title, String description) {
		Message message = ask(SkillPrompt.INSTRUCTIONS, SkillPrompt.posting(title, description),
				SkillPrompt.ANSWER_SCHEMA, Effort.LOW);
		return answer(answers.skills(text(message)), message);
	}

	@Override
	public Answer<List<SuggestedCard>> generateCards(CardTopic topic) {
		// Cards must be correct and get reused, so they're worth more thinking.
		Message message = ask(CardPrompt.INSTRUCTIONS, json.writeValueAsString(CardPrompt.input(topic)),
				CardPrompt.ANSWER_SCHEMA, Effort.MEDIUM);
		return answer(answers.cards(text(message)), message);
	}

	private Message ask(String instructions, String input, Map<String, Object> answerSchema, Effort effort) {
		JsonOutputFormat.Schema.Builder schema = JsonOutputFormat.Schema.builder();
		answerSchema.forEach((key, value) -> schema.putAdditionalProperty(key, JsonValue.from(value)));
		MessageCreateParams request = MessageCreateParams.builder()
			.model(model)
			.maxTokens(MAX_ANSWER_TOKENS)
			.system(instructions)
			.addUserMessage(input)
			.outputConfig(OutputConfig.builder()
				.effort(effort)
				.format(JsonOutputFormat.builder().schema(schema.build()).build())
				.build())
			.build();
		Message message;
		try {
			message = client.messages().create(request);
		}
		catch (AnthropicServiceException ex) {
			throw AiException.forStatus(ex.statusCode());
		}
		catch (AnthropicIoException ex) {
			throw AiException.unavailable(ex);
		}
		catch (AnthropicException ex) {
			throw AiException.badOutput();
		}
		StopReason stopReason = message.stopReason().orElse(null);
		if (StopReason.REFUSAL.equals(stopReason)) {
			throw AiException.refused();
		}
		if (!StopReason.END_TURN.equals(stopReason)) {
			// For example, the answer was cut off.
			throw AiException.badOutput();
		}
		return message;
	}

	/** The answer can come after a block of thinking, so look for the text instead of taking the first block. */
	private static String text(Message message) {
		return message.content()
			.stream()
			.flatMap((block) -> block.text().stream())
			.map((block) -> block.text())
			.reduce((earlier, last) -> last)
			.orElse(null);
	}

	private <T> Answer<T> answer(T content, Message message) {
		return new Answer<>(content, model, Math.toIntExact(message.usage().inputTokens()),
				Math.toIntExact(message.usage().outputTokens()));
	}

}
