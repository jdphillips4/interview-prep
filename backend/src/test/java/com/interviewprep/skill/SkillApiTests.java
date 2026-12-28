package com.interviewprep.skill;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.containsInRelativeOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interviewprep.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SkillApiTests {

	@Autowired
	private MockMvc mvc;

	@Test
	void listsSkillsSortedByName() throws Exception {
		// Different from the order they were inserted in, so this proves we sort.
		mvc.perform(get("/api/skills").with(user("ana@example.com")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[*].name", containsInRelativeOrder("Docker", "Git", "Java", "PostgreSQL", "React")));
	}

	@Test
	void returnsOnlyTheFieldsInTheDto() throws Exception {
		mvc.perform(get("/api/skills").with(user("ana@example.com")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0]", aMapWithSize(3)))
			.andExpect(jsonPath("$[0].id").isNumber())
			.andExpect(jsonPath("$[0].name").value("Docker"))
			.andExpect(jsonPath("$[0].category").value("Tool"));
	}

	@Test
	void requiresLogin() throws Exception {
		mvc.perform(get("/api/skills")).andExpect(status().isUnauthorized());
	}

}
