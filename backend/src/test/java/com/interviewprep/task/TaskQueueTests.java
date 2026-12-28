package com.interviewprep.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interviewprep.TestcontainersConfiguration;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class TaskQueueTests {

	@Autowired
	private TaskQueue queue;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void emptyTheQueue() {
		jdbc.update("DELETE FROM tasks");
	}

	@Test
	void competingWorkersNeverGetTheSameTask() throws Exception {
		int tasks = 40;
		int workers = 8;
		IntStream.range(0, tasks).forEach((i) -> enqueue("task-" + i));
		CyclicBarrier startTogether = new CyclicBarrier(workers);
		Callable<List<Long>> worker = () -> {
			startTogether.await();
			return Stream.generate(queue::claim)
				.takeWhile(Optional::isPresent)
				.map((task) -> task.get().id())
				.toList();
		};

		List<Long> claimed;
		try (ExecutorService threads = Executors.newFixedThreadPool(workers)) {
			claimed = threads.invokeAll(IntStream.range(0, workers).mapToObj((i) -> worker).toList())
				.stream()
				.flatMap((result) -> result.resultNow().stream())
				.toList();
		}

		assertThat(claimed).hasSize(tasks).doesNotHaveDuplicates();
	}

	@Test
	void aSecondWorkerSkipsALockedRowInsteadOfWaiting() throws Exception {
		enqueue("first");
		enqueue("second");
		transaction.executeWithoutResult((status) -> {
			long locked = jdbc.queryForObject("SELECT id FROM tasks ORDER BY id LIMIT 1 FOR UPDATE", Long.class);

			// claim() uses its own transaction, so it meets the lock held by this one.
			assertThat(queue.claim()).hasValueSatisfying((task) -> assertThat(task.id()).isNotEqualTo(locked));
		});
	}

	@Test
	void aTaskWhoseWorkerDiedIsClaimedAgain() {
		enqueue("job");
		Task first = queue.claim().orElseThrow();
		assertThat(queue.claim()).as("still locked").isEmpty();

		expireLocks();

		Task second = queue.claim().orElseThrow();
		assertThat(second.id()).isEqualTo(first.id());
		assertThat(second.attempts()).isEqualTo(2);
	}

	@Test
	void aWorkerThatLostItsClaimCannotFinishTheTask() {
		enqueue("job");
		Task slow = queue.claim().orElseThrow();
		expireLocks();
		Task current = queue.claim().orElseThrow();

		assertThat(complete(slow)).isFalse();
		assertThat(queue.retryAfter(slow, Duration.ZERO, "late")).isFalse();
		assertThat(complete(current)).isTrue();
		assertThat(complete(current)).as("only once").isFalse();
	}

	@Test
	void aRetryWaitsForItsDelay() {
		enqueue("job");
		queue.retryAfter(queue.claim().orElseThrow(), Duration.ofMinutes(1), "ai_unavailable");
		assertThat(queue.claim()).isEmpty();

		jdbc.update("UPDATE tasks SET run_after = now() - interval '1 second'");

		assertThat(queue.claim()).hasValueSatisfying((task) -> assertThat(task.attempts()).isEqualTo(2));
	}

	@Test
	void addingTheSameWorkTwiceKeepsOneTask() {
		enqueue("job");
		enqueue("job");
		assertThat(count()).isEqualTo(1);

		complete(queue.claim().orElseThrow());
		enqueue("job");

		assertThat(queue.claim()).as("already done").isEmpty();
	}

	@Test
	void addingFailedWorkAgainRestartsIt() {
		enqueue("job");
		Task task = queue.claim().orElseThrow();
		transaction.executeWithoutResult((status) -> queue.fail(task, "ai_status_400"));
		assertThat(queue.claim()).isEmpty();

		enqueue("job");

		assertThat(queue.claim()).hasValueSatisfying((again) -> assertThat(again.attempts()).isEqualTo(1));
		assertThat(count()).isEqualTo(1);
	}

	@Test
	void aTaskIsNotAddedIfTheCallersTransactionFails() {
		assertThatThrownBy(() -> transaction.executeWithoutResult((status) -> {
			queue.enqueue("test", "job", "{}");
			throw new IllegalStateException("saving the job failed");
		})).hasMessage("saving the job failed");

		assertThat(count()).isZero();
	}

	@Test
	void refusesToAddATaskOutsideATransaction() {
		assertThatThrownBy(() -> queue.enqueue("test", "job", "{}"))
			.isInstanceOf(IllegalTransactionStateException.class);
	}

	private void enqueue(String key) {
		transaction.executeWithoutResult((status) -> queue.enqueue("test", key, "{}"));
	}

	private boolean complete(Task task) {
		return Boolean.TRUE.equals(transaction.execute((status) -> queue.complete(task)));
	}

	private void expireLocks() {
		jdbc.update("UPDATE tasks SET locked_until = now() - interval '1 second' WHERE status = 'RUNNING'");
	}

	private int count() {
		return jdbc.queryForObject("SELECT count(*) FROM tasks", Integer.class);
	}

}
