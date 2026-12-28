package com.interviewprep.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.interviewprep.TestcontainersConfiguration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/** Runs a real web server with the settings we use online. The test plays the host's proxy. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = { "FORWARD_HEADERS=native",
		"CLIENT_IP_HEADER=CF-Connecting-IP", "SESSION_COOKIE_SECURE=true" })
class ProductionSettingsTests {

	private final HttpClient http = HttpClient.newHttpClient();

	@LocalServerPort
	private int port;

	@Test
	void answersEveryPageAddressWithTheReactApp() throws Exception {
		for (String path : List.of("/", "/jobs/7", "/review?jobId=7", "/login")) {
			HttpResponse<String> response = get(path);
			assertThat(response.statusCode()).as(path).isEqualTo(200);
			assertThat(response.body()).as(path).contains("Test page");
			assertThat(response.headers().firstValue("Cache-Control")).as(path).hasValue("no-cache");
		}
	}

	@Test
	void letsBrowsersKeepAssetsButNotApiAnswers() throws Exception {
		assertThat(get("/assets/app-abc123.js").headers().firstValue("Cache-Control").orElseThrow())
			.contains("max-age=31536000", "immutable");
		assertThat(get("/api/me").headers().firstValue("Cache-Control").orElseThrow()).contains("no-store");
	}

	@Test
	void missingFilesAndUnknownApiAddressesAreNotThePage() throws Exception {
		assertThat(get("/assets/old-file.js").statusCode()).isEqualTo(404);
		assertThat(get("/favicon.ico").statusCode()).isEqualTo(404);
		assertThat(get("/api/nothing-here").statusCode()).isEqualTo(401);
		assertThat(get("/api").statusCode()).isEqualTo(401);
		assertThat(get("/application.properties").statusCode()).isEqualTo(404);
	}

	@Test
	void healthCheckNeedsNoLogin() throws Exception {
		assertThat(get("/api/health").statusCode()).isEqualTo(204);
	}

	@Test
	void sendsSecurityHeadersAndSecureCookies() throws Exception {
		HttpResponse<String> response = get("/api/me");

		assertThat(response.headers().firstValue("Strict-Transport-Security")).isPresent();
		assertThat(response.headers().firstValue("Content-Security-Policy").orElseThrow())
			.contains("default-src 'self'");
		assertThat(response.headers().allValues("Set-Cookie")).isNotEmpty()
			.allSatisfy((cookie) -> assertThat(cookie).contains("Secure"));
	}

	@Test
	void countsLoginAttemptsPerVisitorNotPerProxy() throws Exception {
		for (int i = 0; i < 50; i++) {
			assertThat(login("203.0.113.1", "user" + i + "@example.com")).isEqualTo(401);
		}

		assertThat(login("203.0.113.1", "another@example.com")).isEqualTo(429);
		assertThat(login("203.0.113.2", "another@example.com")).isEqualTo(401);
	}

	private HttpResponse<String> get(String path) throws Exception {
		return http.send(request(path).build(), BodyHandlers.ofString());
	}

	private int login(String address, String email) throws Exception {
		String body = "{\"email\":\"" + email + "\",\"password\":\"wrong password\"}";
		HttpRequest request = request("/api/auth/login").header("CF-Connecting-IP", address)
			.header("Content-Type", "application/json")
			.header("Cookie", "XSRF-TOKEN=test")
			.header("X-XSRF-TOKEN", "test")
			.POST(HttpRequest.BodyPublishers.ofString(body))
			.build();
		return http.send(request, BodyHandlers.ofString()).statusCode();
	}

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).header("X-Forwarded-Proto", "https");
	}

}
