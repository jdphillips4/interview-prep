package com.interviewprep.ai;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Runs a model on this computer through Ollama (https://ollama.com). */
@Component
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "ollama")
class OllamaAiProvider implements AiProvider {

	private static final int MAX_ANSWER_TOKENS = 2500;

	private final RestClient http;

	private final JsonMapper json;

	private final String model;

	OllamaAiProvider(JsonMapper json, @Value("${app.ai.ollama.url}") String url,
			@Value("${app.ai.ollama.model}") String model, @Value("${app.ai.timeout}") Duration timeout) {
		HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
		JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(client);
		requests.setReadTimeout(timeout);
		this.http = RestClient.builder().baseUrl(url).requestFactory(requests).build();
		this.json = json;
		this.model = model;
	}

	@Override
	public Answer<List<SuggestedSkill>> extractSkills(String title, String description) {
		ChatResponse response = chat(SkillPrompt.INSTRUCTIONS, SkillPrompt.posting(title, description),
				SkillPrompt.ANSWER_SCHEMA);
		List<SuggestedSkill> skills = parse(response.message().content(), SkillPrompt.SkillAnswer.class).skills();
		if (skills == null) {
			throw AiException.badOutput();
		}
		return new Answer<>(skills, model, response.promptEvalCount(), response.evalCount());
	}

	@Override
	public Answer<List<SuggestedCard>> generateCards(CardTopic topic) {
		ChatResponse response = chat(CardPrompt.INSTRUCTIONS, json.writeValueAsString(CardPrompt.input(topic)),
				CardPrompt.ANSWER_SCHEMA);
		List<SuggestedCard> cards = parse(response.message().content(), CardPrompt.CardAnswer.class).cards();
		if (cards == null) {
			throw AiException.badOutput();
		}
		return new Answer<>(cards, model, response.promptEvalCount(), response.evalCount());
	}

	private ChatResponse chat(String instructions, String input, Map<String, Object> answerSchema) {
		Map<String, Object> request = Map.of("model", model, "stream", false,
				// Ollama only lets the model write JSON that fits this schema.
				"format", answerSchema, "options",
				Map.of("temperature", 0.1, "num_ctx", contextTokens(instructions, input), "num_predict", MAX_ANSWER_TOKENS), "messages",
				List.of(Map.of("role", "system", "content", instructions), Map.of("role", "user", "content", input)));
		String body;
		try {
			body = http.post()
				.uri("/api/chat")
				.contentType(MediaType.APPLICATION_JSON)
				.body(json.writeValueAsString(request))
				.retrieve()
				.body(String.class);
		}
		catch (RestClientResponseException ex) {
			throw AiException.forStatus(ex.getStatusCode().value());
		}
		catch (RestClientException ex) {
			throw AiException.unavailable(ex);
		}
		ChatResponse response = parse(body, ChatResponse.class);
		if (response.message() == null || !"stop".equals(response.doneReason())) {
			// "length" means the answer was cut off.
			throw AiException.badOutput();
		}
		return response;
	}

	/**
	 * How much text the model can hold at once. Ollama reserves memory for all of it, so we ask for
	 * what this request needs. A token is about 4 letters of English; 3 leaves some room.
	 */
	static int contextTokens(String instructions, String input) {
		int needed = (instructions.length() + input.length()) / 3 + MAX_ANSWER_TOKENS;
		return Math.ceilDiv(needed, 1024) * 1024;
	}

	private <T> T parse(String text, Class<T> type) {
		try {
			T value = (text == null) ? null : json.readValue(text, type);
			if (value == null) {
				throw AiException.badOutput();
			}
			return value;
		}
		catch (JacksonException ex) {
			// Not passing on the cause, because its message can quote the text.
			throw AiException.badOutput();
		}
	}

	private record ChatResponse(Message message, @JsonProperty("done_reason") String doneReason,
			@JsonProperty("prompt_eval_count") int promptEvalCount,
			@JsonProperty("eval_count") int evalCount) {

		private record Message(String content) {
		}

	}

}
