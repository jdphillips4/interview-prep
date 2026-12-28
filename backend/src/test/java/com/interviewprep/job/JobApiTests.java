package com.interviewprep.job;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interviewprep.ApiTestClient;
import com.interviewprep.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class JobApiTests {

	@Autowired
	private MockMvc mvc;

	private ApiTestClient ana;

	@BeforeEach
	void signUp() throws Exception {
		ana = ApiTestClient.signUp(mvc);
	}

	@Test
	void savesAJobAndReturnsIt() throws Exception {
		int id = createJob(ana, "Backend Engineer");

		ana.get("/api/jobs/" + id)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", aMapWithSize(7)))
			.andExpect(jsonPath("$.title").value("Backend Engineer"))
			.andExpect(jsonPath("$.company").value("Acme"))
			.andExpect(jsonPath("$.description").value("Java and SQL"))
			.andExpect(jsonPath("$.createdAt").isString());
	}

	@Test
	void listsNewestFirstWithoutDescriptions() throws Exception {
		createJob(ana, "First");
		createJob(ana, "Second");

		ana.get("/api/jobs")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[*].title", contains("Second", "First")))
			.andExpect(jsonPath("$[0].description").doesNotExist());
	}

	@Test
	void deletesAJob() throws Exception {
		int id = createJob(ana, "Backend Engineer");

		ana.delete("/api/jobs/" + id).andExpect(status().isNoContent());

		ana.get("/api/jobs/" + id).andExpect(status().isNotFound());
		ana.delete("/api/jobs/" + id).andExpect(status().isNotFound());
	}

	@Test
	void hidesJobsFromOtherUsers() throws Exception {
		int id = createJob(ana, "Backend Engineer");
		ApiTestClient ben = ApiTestClient.signUp(mvc);

		ben.get("/api/jobs").andExpect(jsonPath("$", hasSize(0)));
		ben.get("/api/jobs/" + id).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("not_found"));
		ben.delete("/api/jobs/" + id).andExpect(status().isNotFound());
		ana.get("/api/jobs/" + id).andExpect(status().isOk());
	}

	@Test
	void reportsEveryMissingField() throws Exception {
		ana.post("/api/jobs", Map.of("title", "  ", "description", "\0"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.fields.title").value("Enter the job title."))
			.andExpect(jsonPath("$.fields.company").value("Enter the company."))
			.andExpect(jsonPath("$.fields.description").value("Paste the job description."));
	}

	@Test
	void limitsTheDescriptionLength() throws Exception {
		ana.post("/api/jobs", job("Fits", "é".repeat(20_000))).andExpect(status().isAccepted());
		ana.post("/api/jobs", job("Too long", "a".repeat(20_001)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.fields.description").value("Use 20,000 characters or fewer."));
	}

	@Test
	void removesNullCharactersThatPostgresCannotStore() throws Exception {
		ana.post("/api/jobs", job("Engineer", "Java\0 and SQL"))
			.andExpect(status().isAccepted())
			.andExpect(jsonPath("$.description").value("Java and SQL"));
	}

	@Test
	void rejectsHugeRequestsBeforeReadingThem() throws Exception {
		ana.post("/api/jobs", job("Huge", "a".repeat(300_000)))
			.andExpect(status().is(413))
			.andExpect(jsonPath("$.code").value("too_large"));
	}

	@Test
	void limitsJobsPerUser() throws Exception {
		for (int i = 0; i < JobService.MAX_JOBS_PER_USER; i++) {
			createJob(ana, "Job " + i);
		}

		ana.post("/api/jobs", job("One more", "Java"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("job_limit_reached"));
		createJob(ApiTestClient.signUp(mvc), "Someone else's job");
	}

	@Test
	void requiresLogin() throws Exception {
		mvc.perform(get("/api/jobs")).andExpect(status().isUnauthorized());
	}

	private static Map<String, String> job(String title, String description) {
		return Map.of("title", title, "company", "Acme", "description", description);
	}

	private static int createJob(ApiTestClient client, String title) throws Exception {
		String body = client.post("/api/jobs", job(title, "Java and SQL"))
			.andExpect(status().isAccepted())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.id");
	}

}
