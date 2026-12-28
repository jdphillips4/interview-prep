package com.interviewprep.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interviewprep.ApiTestClient;
import com.interviewprep.TestcontainersConfiguration;
import com.interviewprep.user.UserRepository;
import java.util.Map;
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
class DeleteAccountTests {

	private static final Map<String, String> JOB = Map.of("title", "Engineer", "company", "Acme", "description",
			"Java");

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void deletesTheAccountAndItsDataButNobodyElses() throws Exception {
		ApiTestClient ana = ApiTestClient.signUp(mvc);
		ApiTestClient ben = ApiTestClient.signUp(mvc);
		for (ApiTestClient client : new ApiTestClient[] { ana, ben }) {
			client.post("/api/jobs", JOB).andExpect(status().isAccepted());
			client.put("/api/resume", Map.of("content", "Java")).andExpect(status().isOk());
		}
		Long anaId = users.findByEmail(ana.email()).orElseThrow().getId();

		ana.delete("/api/me").andExpect(status().isNoContent());

		assertThat(users.findByEmail(ana.email())).isEmpty();
		assertThat(countFor("job_postings", anaId)).isZero();
		assertThat(countFor("resumes", anaId)).isZero();
		ben.get("/api/resume").andExpect(status().isOk());
		ben.get("/api/jobs").andExpect(jsonPath("$.length()").value(1));
	}

	@Test
	void endsTheAccountsSessionsOnOtherDevices() throws Exception {
		ApiTestClient laptop = ApiTestClient.signUp(mvc);
		ApiTestClient phone = laptop.onAnotherDevice();
		phone.get("/api/me").andExpect(status().isOk());

		laptop.delete("/api/me").andExpect(status().isNoContent());

		phone.get("/api/me").andExpect(status().isUnauthorized());
	}

	private Integer countFor(String table, Long userId) {
		return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE user_id = ?", Integer.class, userId);
	}

}
