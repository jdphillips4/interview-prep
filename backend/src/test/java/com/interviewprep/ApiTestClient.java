package com.interviewprep;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;

/** A logged-in user for API tests. It signs up for real and sends its session and CSRF token. */
public class ApiTestClient {

	private static final AtomicInteger COUNTER = new AtomicInteger();

	private static final JsonMapper JSON = new JsonMapper();

	private final MockMvc mvc;

	private final String email;

	/** A separate address for each client, so tests don't use up each other's rate limit. */
	private final String address;

	private MockHttpSession session;

	private ApiTestClient(MockMvc mvc) {
		int number = COUNTER.incrementAndGet();
		this.mvc = mvc;
		this.email = "user" + number + "@test.example";
		this.address = "10.0." + (number / 256) + "." + (number % 256);
	}

	public static ApiTestClient signUp(MockMvc mvc) throws Exception {
		ApiTestClient client = new ApiTestClient(mvc);
		client.authenticate("/api/auth/signup");
		return client;
	}

	/** The same account logged in somewhere else. */
	public ApiTestClient onAnotherDevice() throws Exception {
		ApiTestClient other = new ApiTestClient(mvc, email);
		other.authenticate("/api/auth/login");
		return other;
	}

	private ApiTestClient(MockMvc mvc, String email) {
		this.mvc = mvc;
		this.email = email;
		this.address = "10.1.0." + (COUNTER.incrementAndGet() % 256);
	}

	private void authenticate(String path) throws Exception {
		var result = post(path, Map.of("email", email, "password", "correct horse")).andReturn();
		if (result.getResponse().getStatus() >= 300) {
			throw new IllegalStateException("Login failed: " + result.getResponse().getContentAsString());
		}
		this.session = (MockHttpSession) result.getRequest().getSession(false);
	}

	public String email() {
		return email;
	}

	public ResultActions get(String path) throws Exception {
		return send(HttpMethod.GET, path, null);
	}

	public ResultActions post(String path, Object body) throws Exception {
		return send(HttpMethod.POST, path, body);
	}

	public ResultActions put(String path, Object body) throws Exception {
		return send(HttpMethod.PUT, path, body);
	}

	public ResultActions delete(String path) throws Exception {
		return send(HttpMethod.DELETE, path, null);
	}

	private ResultActions send(HttpMethod method, String path, Object body) throws Exception {
		MockHttpServletRequestBuilder request = request(method, path).with((r) -> {
			r.setRemoteAddr(address);
			return r;
		});
		if (session != null) {
			request.session(session);
		}
		if (method != HttpMethod.GET) {
			Cookie token = mvc.perform(request(HttpMethod.GET, "/api/me")).andReturn().getResponse().getCookie("XSRF-TOKEN");
			request.cookie(token).header("X-XSRF-TOKEN", token.getValue());
		}
		if (body != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsBytes(body));
		}
		return mvc.perform(request);
	}

}
