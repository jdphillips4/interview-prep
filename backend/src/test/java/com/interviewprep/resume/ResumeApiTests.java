package com.interviewprep.resume;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interviewprep.ApiTestClient;
import com.interviewprep.TestcontainersConfiguration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ResumeApiTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	private ApiTestClient ana;

	@BeforeEach
	void signUp() throws Exception {
		ana = ApiTestClient.signUp(mvc);
	}

	@Test
	void savesThenReplacesTheResume() throws Exception {
		ana.get("/api/resume").andExpect(status().isNotFound());

		ana.put("/api/resume", Map.of("content", "First")).andExpect(status().isOk());
		ana.put("/api/resume", Map.of("content", "Second")).andExpect(status().isOk());

		ana.get("/api/resume")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content").value("Second"))
			.andExpect(jsonPath("$.updatedAt").isString());
	}

	@Test
	void deletesTheResume() throws Exception {
		ana.put("/api/resume", Map.of("content", "Java"));

		ana.delete("/api/resume").andExpect(status().isNoContent());

		ana.get("/api/resume").andExpect(status().isNotFound());
	}

	@Test
	void keepsEachUsersResumeSeparate() throws Exception {
		ApiTestClient ben = ApiTestClient.signUp(mvc);
		ana.put("/api/resume", Map.of("content", "Ana's resume"));

		ben.get("/api/resume").andExpect(status().isNotFound());
		ben.put("/api/resume", Map.of("content", "Ben's resume"));
		ben.delete("/api/resume");

		ana.get("/api/resume").andExpect(jsonPath("$.content").value("Ana's resume"));
	}

	@Test
	void rejectsEmptyAndOverlongResumes() throws Exception {
		ana.put("/api/resume", Map.of("content", " "))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.fields.content").value("Paste your resume."));
		ana.put("/api/resume", Map.of("content", "a".repeat(20_001)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.fields.content").value("Use 20,000 characters or fewer."));
	}

	@Test
	void databaseErrorsDoNotQuoteTheResume() {
		// Breaks the length rule on purpose. By default the error would include the row's text.
		Throwable error = catchThrowable(() -> jdbc.update(
				"INSERT INTO resumes (user_id, content, updated_at) VALUES (1, 'PRIVATE' || repeat('a', 20000), now())"));

		assertThat(error).hasStackTraceContaining("resumes_content_check");
		assertThat(error.getCause().getMessage()).doesNotContain("Failing row");
	}

	@Test
	void requiresLogin() throws Exception {
		mvc.perform(get("/api/resume")).andExpect(status().isUnauthorized());
	}

}
