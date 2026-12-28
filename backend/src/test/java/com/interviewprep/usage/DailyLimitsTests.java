package com.interviewprep.usage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interviewprep.ApiTestClient;
import com.interviewprep.TestcontainersConfiguration;
import com.interviewprep.common.ApiException;
import com.interviewprep.task.TaskWorker;
import com.interviewprep.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = { "app.limits.jobs-per-day=3", "app.limits.retries-per-day=1",
		"app.limits.card-skills-per-day=2" })
@AutoConfigureMockMvc
class DailyLimitsTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TaskWorker worker;

	@Autowired
	private DailyLimits limits;

	@Autowired
	private UserRepository users;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private JdbcTemplate jdbc;

	private ApiTestClient ana;

	@BeforeEach
	void startClean() throws Exception {
		jdbc.update("DELETE FROM tasks");
		jdbc.update("DELETE FROM cards");
		ana = ApiTestClient.signUp(mvc);
	}

	@Test
	void limitsNewJobsEvenAfterDeletingThem() throws Exception {
		for (int i = 0; i < 3; i++) {
			ana.delete("/api/jobs/" + addJob(ana)).andExpect(status().isNoContent());
		}

		saveJob(ana).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.code").value("daily_limit_reached"))
			.andExpect(jsonPath("$.message").value("You can add 3 jobs a day. Try again tomorrow."));
		saveJob(ApiTestClient.signUp(mvc)).andExpect(status().isAccepted());
	}

	@Test
	void startsOverTheNextDay() throws Exception {
		for (int i = 0; i < 3; i++) {
			addJob(ana);
		}
		jdbc.update("UPDATE ai_usage SET used_on = used_on - 1");

		saveJob(ana).andExpect(status().isAccepted());
	}

	@Test
	void doesNotCountRequestsThatWereRejected() throws Exception {
		for (int i = 0; i < 5; i++) {
			ana.post("/api/jobs", Map.of("title", "", "company", "", "description", ""))
				.andExpect(status().isBadRequest());
		}

		saveJob(ana).andExpect(status().isAccepted());
	}

	@Test
	void limitsRetries() throws Exception {
		int job = addJob(ana);
		failJob(job);
		ana.post("/api/jobs/" + job + "/retry", null).andExpect(status().isAccepted());
		ana.post("/api/jobs/" + job + "/retry", null).andExpect(status().isAccepted()); // Already running, so free.
		failJob(job);

		ana.post("/api/jobs/" + job + "/retry", null).andExpect(status().isTooManyRequests());
		ana.get("/api/jobs/" + job).andExpect(jsonPath("$.status").value("FAILED"));
	}

	@Test
	void countsOnlyCardsTheAiMustWrite() throws Exception {
		int job = addJob(ana);
		worker.runNext();
		confirm(ana, job, "Java", "Docker", "SQL").andExpect(status().isTooManyRequests());
		ana.get("/api/jobs/" + job).andExpect(jsonPath("$.status").value("NEEDS_REVIEW"));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM tasks WHERE type = 'generate_cards'", Integer.class))
			.isZero();

		confirm(ana, job, "Java", "Docker").andExpect(status().isOk());
		// Being made already, so confirming again is free.
		confirm(ana, job, "Java", "Docker").andExpect(status().isOk());
		confirm(ana, job, "Java", "Docker", "SQL").andExpect(status().isTooManyRequests());
	}

	@Test
	void requestsAtTheSameMomentCannotGoOver() throws Exception {
		long userId = users.findByEmail(ana.email()).orElseThrow().getId();
		Callable<Boolean> attempt = () -> {
			try {
				transaction.executeWithoutResult((status) -> limits.useJob(userId));
				return true;
			}
			catch (ApiException ex) {
				return false;
			}
		};

		try (var threads = Executors.newFixedThreadPool(8)) {
			int allowed = 0;
			for (var result : threads.invokeAll(Stream.generate(() -> attempt).limit(20).toList())) {
				allowed += result.get() ? 1 : 0;
			}
			assertThat(allowed).isEqualTo(3);
		}
	}

	private void failJob(int job) {
		jdbc.update("UPDATE tasks SET status = 'FAILED'");
		jdbc.update("UPDATE job_postings SET status = 'FAILED' WHERE id = ?", job);
	}

	private static ResultActions saveJob(ApiTestClient client) throws Exception {
		return client.post("/api/jobs", Map.of("title", "Engineer", "company", "Acme", "description", "Java"));
	}

	private static int addJob(ApiTestClient client) throws Exception {
		String body = saveJob(client).andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.id");
	}

	private static ResultActions confirm(ApiTestClient client, int job, String... names) throws Exception {
		List<Map<String, String>> skills = Stream.of(names)
			.map((name) -> Map.of("name", name, "importance", "REQUIRED"))
			.toList();
		return client.put("/api/jobs/" + job + "/skills", Map.of("skills", skills));
	}

}
