package com.interviewprep.task;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The background queue, stored in the tasks table. */
@Repository
public class TaskQueue {

	private final JdbcClient jdbc;

	private final Clock clock;

	private final Duration lockDuration;

	TaskQueue(JdbcClient jdbc, Clock clock, @Value("${app.worker.lock-duration}") Duration lockDuration) {
		this.jdbc = jdbc;
		this.clock = clock;
		this.lockDuration = lockDuration;
	}

	/**
	 * Adds a task, or restarts it if it failed. If it's already waiting, running or done, it isn't
	 * changed, but its row stays locked until the caller's transaction ends. Must run in the caller's
	 * transaction, so the task and the data it's about are saved together or not at all.
	 * @return whether this added or restarted the task
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public boolean enqueue(String type, String idempotencyKey, String payload) {
		return jdbc.sql("""
				INSERT INTO tasks (type, payload, idempotency_key, status, run_after, created_at)
				VALUES (:type, :payload::jsonb, :key, 'PENDING', :now, :now)
				ON CONFLICT (idempotency_key) DO UPDATE
				SET status = 'PENDING', attempts = 0, run_after = excluded.run_after, last_error = NULL
				WHERE tasks.status = 'FAILED'
				""")
			.param("type", type)
			.param("payload", payload)
			.param("key", idempotencyKey)
			.param("now", now())
			.update() == 1;
	}

	/** The status of each task that exists, by idempotency key. */
	public Map<String, String> statuses(Collection<String> idempotencyKeys) {
		if (idempotencyKeys.isEmpty()) {
			return Map.of();
		}
		Map<String, String> statuses = new HashMap<>();
		jdbc.sql("SELECT idempotency_key, status FROM tasks WHERE idempotency_key IN (:keys)")
			.param("keys", idempotencyKeys)
			.query((RowCallbackHandler) (row) -> statuses.put(row.getString(1), row.getString(2)));
		return statuses;
	}

	/**
	 * Takes the next task that's ready, or one whose worker disappeared. SKIP LOCKED makes two
	 * workers asking at once get different tasks, instead of one waiting for the other. The claim is
	 * saved as soon as this returns, so no transaction stays open during the AI call.
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public Optional<Task> claim() {
		return jdbc.sql("""
				UPDATE tasks
				SET status = 'RUNNING', attempts = attempts + 1, locked_until = :lockedUntil
				WHERE id = (
				    SELECT id FROM tasks
				    WHERE (status = 'PENDING' AND run_after <= :now)
				       OR (status = 'RUNNING' AND locked_until < :now)
				    ORDER BY run_after, id
				    LIMIT 1
				    FOR UPDATE SKIP LOCKED
				)
				RETURNING id, type, payload, attempts, locked_until
				""")
			.param("now", now())
			.param("lockedUntil", now().plus(lockDuration))
			.query((row, number) -> new Task(row.getLong("id"), row.getString("type"), row.getString("payload"),
					row.getInt("attempts"), row.getObject("locked_until", OffsetDateTime.class)))
			.optional();
	}

	/** Marks the task done. Returns false if this worker's claim has been taken over. */
	@Transactional(propagation = Propagation.MANDATORY)
	public boolean complete(Task task) {
		return finish(task, "DONE", now(), null);
	}

	@Transactional
	public boolean retryAfter(Task task, Duration delay, String error) {
		return finish(task, "PENDING", now().plus(delay), error);
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public boolean fail(Task task, String error) {
		return finish(task, "FAILED", now(), error);
	}

	private boolean finish(Task task, String status, OffsetDateTime runAfter, String error) {
		return jdbc.sql("""
				UPDATE tasks
				SET status = :status, run_after = :runAfter, last_error = :error, locked_until = NULL
				WHERE id = :id AND status = 'RUNNING' AND locked_until = :lockedUntil
				""")
			.param("status", status)
			.param("runAfter", runAfter)
			.param("error", error)
			.param("id", task.id())
			.param("lockedUntil", task.lockedUntil())
			.update() == 1;
	}

	/** Postgres stores microseconds, so round to match what comes back. */
	private OffsetDateTime now() {
		return clock.instant().truncatedTo(ChronoUnit.MICROS).atOffset(ZoneOffset.UTC);
	}

}
