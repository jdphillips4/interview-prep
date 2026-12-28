package com.interviewprep.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interviewprep.TestcontainersConfiguration;
import com.interviewprep.user.UserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTests {

	private static final String PASSWORD = "correct horse";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private AuthRateLimiter rateLimiter;

	@BeforeEach
	void startClean() {
		users.deleteAll();
		rateLimiter.clear();
	}

	@Test
	void signupCreatesTheAccountAndLogsIn() throws Exception {
		MockHttpSession session = session(signup("Ana@Example.com", PASSWORD).andExpect(status().isCreated())
			.andExpect(jsonPath("$", aMapWithSize(2)))
			.andExpect(jsonPath("$.email").value("ana@example.com")));

		mvc.perform(get("/api/me").session(session))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.email").value("ana@example.com"));
	}

	@Test
	void storesABcryptHashInsteadOfThePassword() throws Exception {
		signup("ana@example.com", PASSWORD);

		String hash = users.findByEmail("ana@example.com").orElseThrow().getPasswordHash();
		assertThat(hash).startsWith("{bcrypt}").doesNotContain(PASSWORD);
	}

	@Test
	void rejectsAnEmailThatIsAlreadyRegisteredInAnyCase() throws Exception {
		signup("ana@example.com", PASSWORD);

		signup("ANA@example.com", PASSWORD).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("email_taken"));
		assertThat(users.count()).isEqualTo(1);
	}

	@Test
	void reportsEveryInvalidSignupField() throws Exception {
		signup("not-an-email", "short").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("validation_failed"))
			.andExpect(jsonPath("$.fields.email").value("Enter a valid email address."))
			.andExpect(jsonPath("$.fields.password").value("Use at least 8 characters."));
	}

	@Test
	void rejectsPasswordsBcryptCannotFullyUse() throws Exception {
		signup("ana@example.com", "é".repeat(37)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.fields.password").exists());
		signup("ana@example.com", "é".repeat(36)).andExpect(status().isCreated());
	}

	@Test
	void logsInWithTheRightPassword() throws Exception {
		signup("ana@example.com", PASSWORD);

		MockHttpSession session = session(login("ANA@example.com", PASSWORD).andExpect(status().isOk()));

		mvc.perform(get("/api/me").session(session)).andExpect(status().isOk());
	}

	@Test
	void givesTheSameErrorForAWrongPasswordAndAnUnknownEmail() throws Exception {
		signup("ana@example.com", PASSWORD);

		String wrongPassword = login("ana@example.com", "wrong password").andExpect(status().isUnauthorized())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String unknownEmail = login("nobody@example.com", PASSWORD).andExpect(status().isUnauthorized())
			.andReturn()
			.getResponse()
			.getContentAsString();

		assertThat(wrongPassword).contains("invalid_credentials").isEqualTo(unknownEmail);
	}

	@Test
	void changesTheSessionIdAtLogin() throws Exception {
		signup("ana@example.com", PASSWORD);
		MockHttpSession planted = new MockHttpSession();
		String plantedId = planted.getId();

		mvc.perform(json(post("/api/auth/login").session(planted), "ana@example.com", PASSWORD).with(csrfFromCookie()))
			.andExpect(status().isOk());

		assertThat(planted.getId()).isNotEqualTo(plantedId);
	}

	@Test
	void logoutEndsTheSession() throws Exception {
		MockHttpSession session = session(signup("ana@example.com", PASSWORD));

		mvc.perform(post("/api/auth/logout").session(session).with(csrfFromCookie())).andExpect(status().isNoContent());

		assertThat(session.isInvalid()).isTrue();
	}

	@Test
	void eachUserSeesOnlyTheirOwnAccount() throws Exception {
		MockHttpSession ana = session(signup("ana@example.com", PASSWORD));
		MockHttpSession ben = session(signup("ben@example.com", PASSWORD));

		mvc.perform(get("/api/me").session(ana)).andExpect(jsonPath("$.email").value("ana@example.com"));
		mvc.perform(get("/api/me").session(ben)).andExpect(jsonPath("$.email").value("ben@example.com"));
	}

	@Test
	void requiresLoginAndGivesVisitorsNoSession() throws Exception {
		var result = mvc.perform(get("/api/me"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("not_authenticated"))
			.andReturn();

		assertThat(result.getRequest().getSession(false)).isNull();
	}

	@Test
	void blocksPostsWithoutACsrfToken() throws Exception {
		mvc.perform(json(post("/api/auth/signup"), "ana@example.com", PASSWORD))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("forbidden"));
		assertThat(users.count()).isZero();
	}

	@Test
	void acceptsTheCsrfCookieSentBackAsAHeader() throws Exception {
		Cookie token = fetchCsrfCookie();
		assertThat(token.isHttpOnly()).as("React must be able to read it").isFalse();

		mvc.perform(json(post("/api/auth/signup"), "ana@example.com", PASSWORD).with(csrfFromCookie()))
			.andExpect(status().isCreated());
	}

	@Test
	void rejectsACsrfHeaderThatDoesNotMatchTheCookie() throws Exception {
		mvc.perform(json(post("/api/auth/signup"), "ana@example.com", PASSWORD).cookie(fetchCsrfCookie())
			.header("X-XSRF-TOKEN", "a-guess")).andExpect(status().isForbidden());
	}

	@Test
	void limitsLoginAttemptsPerAccount() throws Exception {
		signup("ana@example.com", PASSWORD);
		signup("ben@example.com", PASSWORD);
		for (int i = 0; i < AuthRateLimiter.LOGINS_PER_ACCOUNT; i++) {
			login("ana@example.com", "wrong password").andExpect(status().isUnauthorized());
		}

		// Even the right password is refused now, so guessing on is pointless.
		login("ana@example.com", PASSWORD).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.code").value("too_many_attempts"));
		login("ben@example.com", PASSWORD).andExpect(status().isOk());
	}

	@Test
	void aSuccessfulLoginResetsTheCount() throws Exception {
		signup("ana@example.com", PASSWORD);
		for (int round = 0; round < 2; round++) {
			for (int i = 0; i < AuthRateLimiter.LOGINS_PER_ACCOUNT - 1; i++) {
				login("ana@example.com", "wrong password").andExpect(status().isUnauthorized());
			}
			login("ana@example.com", PASSWORD).andExpect(status().isOk());
		}
	}

	@Test
	void usesTheSameErrorShapeForMalformedJson() throws Exception {
		mvc.perform(post("/api/auth/login").with(csrfFromCookie()).contentType(MediaType.APPLICATION_JSON).content("{oops"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("bad_request"))
			.andExpect(jsonPath("$.fields", aMapWithSize(0)));
	}

	@Test
	void usesTheSameErrorShapeForUnknownUrls() throws Exception {
		MockHttpSession session = session(signup("ana@example.com", PASSWORD));

		mvc.perform(get("/api/nope").session(session))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("not_found"));
	}

	private Cookie fetchCsrfCookie() throws Exception {
		return mvc.perform(get("/api/me")).andReturn().getResponse().getCookie("XSRF-TOKEN");
	}

	/**
	 * Does what the browser does: gets the token cookie, then copies it into a header. Spring's own
	 * csrf() test helper swaps out our cookie storage, so it would hide mistakes in our setup.
	 */
	private RequestPostProcessor csrfFromCookie() throws Exception {
		Cookie token = fetchCsrfCookie();
		return (request) -> {
			request.setCookies(token);
			request.addHeader("X-XSRF-TOKEN", token.getValue());
			return request;
		};
	}

	private ResultActions signup(String email, String password) throws Exception {
		return mvc.perform(json(post("/api/auth/signup"), email, password).with(csrfFromCookie()));
	}

	private ResultActions login(String email, String password) throws Exception {
		return mvc.perform(json(post("/api/auth/login"), email, password).with(csrfFromCookie()));
	}

	private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String email,
			String password) {
		return request.contentType(MediaType.APPLICATION_JSON)
			.characterEncoding("UTF-8")
			.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
	}

	private static MockHttpSession session(ResultActions result) {
		return (MockHttpSession) result.andReturn().getRequest().getSession(false);
	}

}
