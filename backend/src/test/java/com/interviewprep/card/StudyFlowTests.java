package com.interviewprep.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interviewprep.ApiTestClient;
import com.interviewprep.TestcontainersConfiguration;
import com.interviewprep.ai.AiProvider;
import com.interviewprep.ai.AiProvider.Answer;
import com.interviewprep.ai.AiProvider.CardTopic;
import com.interviewprep.ai.AiProvider.SuggestedCard;
import com.interviewprep.ai.AiProvider.SuggestedSkill;
import com.interviewprep.ai.ExtractedSkill.Importance;
import com.interviewprep.job.ConfirmSkillsRequest;
import com.interviewprep.job.JobService;
import com.interviewprep.task.TaskException;
import com.interviewprep.task.TaskWorker;
import com.interviewprep.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** From confirming a job's skills to reviewing the cards, with a scripted AI. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class StudyFlowTests {

	private static final String SECRET = "Project Falcon launches in May";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TaskWorker worker;

	@Autowired
	private JobService jobService;

	@Autowired
	private UserRepository users;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private JdbcTemplate jdbc;

	@MockitoBean
	private AiProvider ai;

	private ApiTestClient ana;

	private ApiTestClient ben;

	@BeforeEach
	void startClean() throws Exception {
		jdbc.update("DELETE FROM tasks");
		jdbc.update("DELETE FROM cards");
		given(ai.extractSkills(any(), any()))
			.willReturn(new Answer<>(List.of(new SuggestedSkill("Java", "Language", "REQUIRED", "Java")), "test", 1, 1));
		willAnswer((call) -> cardsFor(call.getArgument(0))).given(ai).generateCards(any());
		ana = ApiTestClient.signUp(mvc);
		ben = ApiTestClient.signUp(mvc);
	}

	// Editing skills

	@Test
	void savesTheUsersCorrections() throws Exception {
		int job = processedJob(ana);

		confirm(ana, job, skill("java", "NICE_TO_HAVE"), skill("Docker", "REQUIRED"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("READY"))
			.andExpect(jsonPath("$.skills[*].name", contains("Docker", "Java")))
			.andExpect(jsonPath("$.skills[0].evidence").doesNotExist())
			.andExpect(jsonPath("$.skills[1].evidence").value("Java"))
			.andExpect(jsonPath("$.skills[1].importance").value("NICE_TO_HAVE"));

		confirm(ana, job, skill("Docker", "REQUIRED")).andExpect(jsonPath("$.skills[*].name", contains("Docker")));
	}

	@Test
	void mergesTwoNamesForOneSkillAndKeepsRequired() throws Exception {
		confirm(ana, processedJob(ana), skill("PostgreSQL", "NICE_TO_HAVE"), skill("postgres", "REQUIRED"))
			.andExpect(jsonPath("$.skills", hasSize(1)))
			.andExpect(jsonPath("$.skills[0].importance").value("REQUIRED"));
	}

	@Test
	void rejectsInvalidSkillLists() throws Exception {
		int job = processedJob(ana);

		confirm(ana, job).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.fields.skills").value("Add at least one skill."));
		confirm(ana, job, skill(" ", "REQUIRED")).andExpect(status().isBadRequest());
		confirm(ana, job, skill("x".repeat(61), "REQUIRED")).andExpect(status().isBadRequest());
		confirm(ana, job, skill("Java", "URGENT")).andExpect(status().isBadRequest());
		ana.get("/api/jobs/" + job).andExpect(jsonPath("$.status").value("NEEDS_REVIEW"));
	}

	@Test
	void waitsForTheAiBeforeAcceptingCorrections() throws Exception {
		int job = saveJob(ana);

		confirm(ana, job, skill("Java", "REQUIRED")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("job_processing"));
	}

	@Test
	void nobodyCanEditSomeoneElsesSkills() throws Exception {
		int job = processedJob(ana);

		confirm(ben, job, skill("Docker", "REQUIRED")).andExpect(status().isNotFound());

		ana.get("/api/jobs/" + job).andExpect(jsonPath("$.skills[*].name", contains("Java")));
	}

	// Making cards

	@Test
	void makesCardsInTheBackground() throws Exception {
		int job = processedJob(ana);
		confirm(ana, job, skill("Java", "REQUIRED")).andExpect(jsonPath("$.skills[0].cardStatus").value("GENERATING"))
			.andExpect(jsonPath("$.skills[0].cardCount").value(0));

		worker.runNext();

		ana.get("/api/jobs/" + job)
			.andExpect(jsonPath("$.skills[0].cardStatus").value("READY"))
			.andExpect(jsonPath("$.skills[0].cardCount").value(5));
		due(ana, "").andExpect(jsonPath("$", hasSize(5))).andExpect(jsonPath("$[*].skill", everyItem(is("Java"))));
	}

	@Test
	void tellsTheAiOnlyTheSkillAndNeverTheJobOrResume() throws Exception {
		ana.put("/api/resume", Map.of("content", SECRET)).andExpect(status().isOk());
		confirm(ana, processedJob(ana), skill("Java", "REQUIRED"));

		worker.runNext();

		ArgumentCaptor<CardTopic> topic = ArgumentCaptor.forClass(CardTopic.class);
		verify(ai).generateCards(topic.capture());
		assertThat(topic.getValue()).isEqualTo(new CardTopic("Java", "Language", "MEDIUM"));
		assertThat(jdbc.queryForList("SELECT payload::text FROM tasks", String.class))
			.noneMatch((payload) -> payload.contains("Falcon"));
	}

	@Test
	void reusesCardsThatExist() throws Exception {
		confirm(ana, processedJob(ana), skill("Java", "REQUIRED"));
		worker.runNext();

		int job = processedJob(ben);
		confirm(ben, job, skill("Java", "REQUIRED")).andExpect(jsonPath("$.skills[0].cardStatus").value("READY"))
			.andExpect(jsonPath("$.skills[0].cardCount").value(5));

		assertThat(worker.runNext()).isFalse();
		verify(ai, times(1)).generateCards(any());
	}

	@Test
	void twoUsersWaitingForOneSkillShareTheWork() throws Exception {
		confirm(ana, processedJob(ana), skill("Java", "REQUIRED"));
		int bensJob = processedJob(ben);
		// Ben confirms while the AI is busy with Ana's request.
		willAnswer((call) -> {
			confirm(ben, bensJob, skill("Java", "REQUIRED"));
			return cardsFor(call.getArgument(0));
		}).given(ai).generateCards(any());

		worker.runNext();

		assertThat(worker.runNext()).as("no second task").isFalse();
		due(ana, "").andExpect(jsonPath("$", hasSize(5)));
		due(ben, "").andExpect(jsonPath("$", hasSize(5)));
	}

	@Test
	void aUserConfirmingAsTheWorkerFinishesStillGetsCards() throws Exception {
		confirm(ana, processedJob(ana), skill("Java", "REQUIRED"));
		long bensJob = processedJob(ben);
		long benId = users.findByEmail(ben.email()).orElseThrow().getId();

		CountDownLatch aiCalled = new CountDownLatch(1);
		CountDownLatch benConfirmed = new CountDownLatch(1);
		willAnswer((call) -> {
			aiCalled.countDown();
			benConfirmed.await();
			return cardsFor(call.getArgument(0));
		}).given(ai).generateCards(any());
		CompletableFuture<Boolean> working = CompletableFuture.supplyAsync(worker::runNext);
		aiCalled.await();

		transaction.executeWithoutResult((status) -> {
			jobService.confirmSkills(benId, bensJob,
					new ConfirmSkillsRequest(List.of(new ConfirmSkillsRequest.Skill("Java", Importance.REQUIRED))));
			benConfirmed.countDown();
			// Ben's change isn't committed, so the worker can't see it yet. It has to wait for him.
			assertThatThrownBy(() -> working.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
		});

		assertThat(working.get(10, TimeUnit.SECONDS)).isTrue();
		due(ben, "").andExpect(jsonPath("$", hasSize(5)));
	}

	@Test
	void runningTheTaskTwiceAddsNoDuplicates() throws Exception {
		int job = processedJob(ana);
		confirm(ana, job, skill("Java", "REQUIRED"));
		// A second worker takes over and finishes while the first is still waiting for the AI.
		willAnswer((call) -> {
			willAnswer((again) -> cardsFor(again.getArgument(0))).given(ai).generateCards(any());
			jdbc.update("UPDATE tasks SET locked_until = now() - interval '1 second' WHERE status = 'RUNNING'");
			assertThat(worker.runNext()).isTrue();
			return cardsFor(call.getArgument(0));
		}).given(ai).generateCards(any());

		worker.runNext();

		assertThat(jdbc.queryForObject("SELECT count(*) FROM cards", Integer.class)).isEqualTo(5);
	}

	@Test
	void offersARetryWhenMakingCardsFails() throws Exception {
		willThrow(new TaskException("ai_status_400", false, null)).given(ai).generateCards(any());
		int job = processedJob(ana);
		confirm(ana, job, skill("Java", "REQUIRED"));
		worker.runNext();
		ana.get("/api/jobs/" + job).andExpect(jsonPath("$.skills[0].cardStatus").value("FAILED"));
		ben.post("/api/jobs/" + job + "/retry", null).andExpect(status().isNotFound());

		willAnswer((call) -> cardsFor(call.getArgument(0))).given(ai).generateCards(any());
		ana.post("/api/jobs/" + job + "/retry", null)
			.andExpect(status().isAccepted())
			.andExpect(jsonPath("$.skills[0].cardStatus").value("GENERATING"));
		worker.runNext();

		ana.get("/api/jobs/" + job).andExpect(jsonPath("$.skills[0].cardCount").value(5));
	}

	@Test
	void keepsCardsForUnknownSkillNamesPrivate() throws Exception {
		confirm(ana, processedJob(ana), skill("Falconlang", "REQUIRED"));
		worker.runNext();
		int bensJob = processedJob(ben);

		confirm(ben, bensJob, skill("Falconlang", "REQUIRED")).andExpect(jsonPath("$.skills[0].cardCount").value(0));

		due(ana, "").andExpect(jsonPath("$", hasSize(5)));
		due(ben, "").andExpect(jsonPath("$", hasSize(0)));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM cards WHERE owner_id IS NULL", Integer.class)).isZero();
		worker.runNext();
		due(ben, "").andExpect(jsonPath("$", hasSize(5)));
		due(ana, "").andExpect(jsonPath("$", hasSize(5)));
	}

	@Test
	void copesWithAnAccountDeletedWhileItsCardsAreMade() throws Exception {
		confirm(ana, processedJob(ana), skill("Falconlang", "REQUIRED"));
		willAnswer((call) -> {
			ana.delete("/api/me").andExpect(status().isNoContent());
			return cardsFor(call.getArgument(0));
		}).given(ai).generateCards(any());

		worker.runNext();

		assertThat(jdbc.queryForObject("SELECT count(*) FROM cards", Integer.class)).isZero();
		assertThat(jdbc.queryForList("SELECT status FROM tasks WHERE type = 'generate_cards'", String.class))
			.containsExactly("DONE");
	}

	// Writing your own cards

	@Test
	void addsAPrivateCardToTheWritersDeckOnly() throws Exception {
		ana.post("/api/cards", card("java", "My question?"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.skill").value("Java"));

		due(ana, "").andExpect(jsonPath("$[*].question", contains("My question?")));
		confirm(ben, processedJob(ben), skill("Java", "REQUIRED"));
		worker.runNext();
		due(ben, "").andExpect(jsonPath("$[*].question", not(hasItem("My question?"))));
	}

	@Test
	void anOwnCardDoesNotStopTheAiFromMakingCards() throws Exception {
		for (int i = 0; i < 5; i++) {
			ana.post("/api/cards", card("Java", "Question " + i)).andExpect(status().isCreated());
		}

		confirm(ana, processedJob(ana), skill("Java", "REQUIRED"))
			.andExpect(jsonPath("$.skills[0].cardStatus").value("GENERATING"));
	}

	@Test
	void rejectsInvalidAndDuplicateCards() throws Exception {
		ana.post("/api/cards", card("Java", "Same?")).andExpect(status().isCreated());

		ana.post("/api/cards", card("Java", "SAME?")).andExpect(status().isConflict());
		ben.post("/api/cards", card("Java", "Same?")).andExpect(status().isCreated());
		ana.post("/api/cards", Map.of("skill", "", "question", " "))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.fields.skill").exists())
			.andExpect(jsonPath("$.fields.question").exists())
			.andExpect(jsonPath("$.fields.answer").exists());
	}

	// Reviewing

	@Test
	void savesAReviewOnceEvenIfItIsSentTwice() throws Exception {
		int cardId = ownCard(ana, "Question?");
		Map<String, Object> review = Map.of("id", UUID.randomUUID(), "cardId", cardId, "rating", "GOOD");

		ana.post("/api/reviews", review).andExpect(status().isNoContent());
		ana.post("/api/reviews", review).andExpect(status().isNoContent());

		assertThat(jdbc.queryForList("SELECT rating FROM reviews WHERE card_id = ?", String.class, cardId))
			.containsExactly("GOOD");
	}

	@Test
	void nobodyCanReviewACardOutsideTheirDeck() throws Exception {
		int cardId = ownCard(ana, "Private?");

		ben.post("/api/reviews", Map.of("id", UUID.randomUUID(), "cardId", cardId, "rating", "GOOD"))
			.andExpect(status().isNotFound());
		due(ben, "").andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void rejectsInvalidReviews() throws Exception {
		int cardId = ownCard(ana, "Question?");

		ana.post("/api/reviews", Map.of("cardId", cardId, "rating", "GOOD")).andExpect(status().isBadRequest());
		ana.post("/api/reviews", Map.of("id", UUID.randomUUID(), "cardId", cardId, "rating", "PERFECT"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void showsUnratedCardsFirstThenTheOnesRatedLongestAgo() throws Exception {
		int first = ownCard(ana, "First?");
		int second = ownCard(ana, "Second?");
		ownCard(ana, "Third?");
		rate(ana, second);
		rate(ana, first);

		due(ana, "").andExpect(jsonPath("$[*].question", contains("Third?", "Second?", "First?")));
	}

	@Test
	void canReviewOneJobsSkills() throws Exception {
		ownCard(ana, "About Java?");
		ana.post("/api/cards", card("Docker", "About Docker?"));
		int job = processedJob(ana);
		confirm(ana, job, skill("Docker", "REQUIRED"));

		due(ana, "?jobId=" + job).andExpect(jsonPath("$[*].question", contains("About Docker?")));
		due(ana, "").andExpect(jsonPath("$[*].question", containsInAnyOrder("About Java?", "About Docker?")));
		due(ben, "?jobId=" + job).andExpect(status().isNotFound());
	}

	private int saveJob(ApiTestClient client) throws Exception {
		return id(client.post("/api/jobs",
				Map.of("title", "Engineer", "company", "Acme", "description", "Java. " + SECRET)));
	}

	/** A job whose skills the AI has found, ready for the user to check. */
	private int processedJob(ApiTestClient client) throws Exception {
		int id = saveJob(client);
		// Finish only this job's task, and leave any waiting card tasks alone.
		jdbc.update("UPDATE tasks SET run_after = now() + interval '1 hour' WHERE type = 'generate_cards' AND status = 'PENDING'");
		worker.runNext();
		jdbc.update("UPDATE tasks SET run_after = now() - interval '1 second' WHERE type = 'generate_cards' AND status = 'PENDING'");
		return id;
	}

	private int ownCard(ApiTestClient client, String question) throws Exception {
		return id(client.post("/api/cards", card("Java", question)));
	}

	private void rate(ApiTestClient client, int cardId) throws Exception {
		client.post("/api/reviews", Map.of("id", UUID.randomUUID(), "cardId", cardId, "rating", "GOOD"))
			.andExpect(status().isNoContent());
	}

	private static ResultActions due(ApiTestClient client, String query) throws Exception {
		return client.get("/api/reviews/due" + query);
	}

	@SafeVarargs
	private static ResultActions confirm(ApiTestClient client, int job, Map<String, String>... skills)
			throws Exception {
		return client.put("/api/jobs/" + job + "/skills", Map.of("skills", new ArrayList<>(Stream.of(skills).toList())));
	}

	private static Map<String, String> skill(String name, String importance) {
		return Map.of("name", name, "importance", importance);
	}

	private static Map<String, String> card(String skill, String question) {
		return Map.of("skill", skill, "question", question, "answer", "An answer");
	}

	private static Answer<List<SuggestedCard>> cardsFor(CardTopic topic) {
		return new Answer<>(IntStream.rangeClosed(1, 5)
			.mapToObj((i) -> new SuggestedCard(topic.skill() + " question " + i + "?", "Answer " + i))
			.toList(), "test", 1, 1);
	}

	private static int id(ResultActions result) throws Exception {
		return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
	}

}
