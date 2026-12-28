package com.interviewprep.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interviewprep.ai.AiProvider.CardTopic;
import com.interviewprep.ai.AiProvider.SuggestedCard;
import com.interviewprep.ai.AiProvider.SuggestedSkill;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Talks to a small web server that pretends to be Claude, so tests never cost money. */
class ClaudeAiProviderTests {

	private static final CardTopic JAVA = new CardTopic("Java", "Language", "MEDIUM");

	private final JsonMapper json = new JsonMapper();

	private final AtomicInteger requests = new AtomicInteger();

	private HttpServer server;

	private int status = 200;

	private String reply;

	private Duration delay = Duration.ZERO;

	private String received;

	private String key;

	@BeforeEach
	void startServer() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
		server.createContext("/v1/messages", (exchange) -> {
			requests.incrementAndGet();
			key = exchange.getRequestHeaders().getFirst("Authorization");
			received = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
			try {
				Thread.sleep(delay);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
			byte[] body = reply.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(status, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		server.start();
	}

	@AfterEach
	void stopServer() {
		server.stop(0);
	}

	@Test
	void readsSkillsAfterABlockOfThinking() {
		reply = message("""
				{"skills":[{"name":"Java","category":"Language","importance":"REQUIRED","evidence":"Java"}]}""",
				"end_turn");

		var answer = provider().extractSkills("Engineer", "Java");

		assertThat(answer.content()).containsExactly(new SuggestedSkill("Java", "Language", "REQUIRED", "Java"));
		assertThat(answer.model()).isEqualTo("test-model");
		assertThat(answer.inputTokens()).isEqualTo(120);
		assertThat(answer.outputTokens()).isEqualTo(30);
		assertThat(key).isEqualTo("Bearer test-key");
	}

	@Test
	void sendsOnlyTheTopicAndAsksForOurFormat() {
		reply = message("{\"cards\":[{\"question\":\"What is Java?\",\"answer\":\"A language.\"}]}", "end_turn");

		assertThat(provider().generateCards(JAVA).content())
			.containsExactly(new SuggestedCard("What is Java?", "A language."));

		JsonNode request = json.readTree(received);
		assertThat(request.get("messages").size()).isEqualTo(1);
		JsonNode content = request.get("messages").get(0).get("content");
		String input = content.isString() ? content.asString() : content.get(0).get("text").asString();
		assertThat(json.readTree(input)).isEqualTo(
				json.valueToTree(Map.of("skill", "Java", "category", "Language", "difficulty", "MEDIUM")));
		assertThat(request.at("/output_config/format/schema"))
			.isEqualTo(json.valueToTree(CardPrompt.ANSWER_SCHEMA));
	}

	@ParameterizedTest
	@CsvSource({ "429,true", "500,true", "529,true", "400,false", "401,false" })
	void retriesOnlyErrorsThatMayClearUp(int errorStatus, boolean retryable) {
		status = errorStatus;
		reply = "{\"type\":\"error\",\"error\":{\"type\":\"some_error\",\"message\":\"private words\"}}";

		assertThatThrownBy(() -> provider().generateCards(JAVA))
			.isInstanceOfSatisfying(AiException.class, (ex) -> {
				assertThat(ex.isRetryable()).isEqualTo(retryable);
				assertThat(ex).hasNoCause().hasMessageNotContaining("private words");
			});
		assertThat(requests).as("the queue retries, not the SDK").hasValue(1);
	}

	@ParameterizedTest
	@CsvSource({ "max_tokens,true", "refusal,false" })
	void rejectsAnswersThatDidNotFinish(String stopReason, boolean retryable) {
		reply = message("{\"cards\":[]}", stopReason);

		assertThatThrownBy(() -> provider().generateCards(JAVA)).isInstanceOfSatisfying(AiException.class,
				(ex) -> assertThat(ex.isRetryable()).isEqualTo(retryable));
	}

	@Test
	void rejectsAnswersInTheWrongFormat() {
		for (String text : List.of("not json", "{}", "null")) {
			reply = message(text, "end_turn");
			assertThatThrownBy(() -> provider().generateCards(JAVA)).as(text).isInstanceOf(AiException.class);
		}
	}

	@Test
	void givesUpWaitingAfterTheTimeout() {
		delay = Duration.ofSeconds(3);
		reply = message("{\"cards\":[]}", "end_turn");

		assertThatThrownBy(() -> provider(Duration.ofMillis(300)).generateCards(JAVA))
			.isInstanceOfSatisfying(AiException.class, (ex) -> assertThat(ex.isRetryable()).isTrue());
		assertThat(requests).hasValue(1);
	}

	@Test
	void refusesToStartWithoutAKey() {
		assertThatThrownBy(() -> new ClaudeAiProvider(json, "http://localhost", " ", "m", Duration.ofSeconds(1)))
			.hasMessageContaining("ANTHROPIC_API_KEY");
	}

	private ClaudeAiProvider provider() {
		return provider(Duration.ofSeconds(5));
	}

	private ClaudeAiProvider provider(Duration timeout) {
		return new ClaudeAiProvider(json, "http://localhost:" + server.getAddress().getPort(), "test-key",
				"test-model", timeout);
	}

	private String message(String text, String stopReason) {
		return json.writeValueAsString(Map.of("id", "msg_1", "type", "message", "role", "assistant", "model",
				"test-model", "content",
				List.of(Map.of("type", "thinking", "thinking", "", "signature", "abc"),
						Map.of("type", "text", "text", text)),
				"stop_reason", stopReason, "usage", Map.of("input_tokens", 120, "output_tokens", 30)));
	}

}
