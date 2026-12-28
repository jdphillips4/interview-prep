package com.interviewprep.task;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Takes tasks from the queue and does them, one at a time. */
@Component
public class TaskWorker {

	static final int MAX_ATTEMPTS = 5;

	private static final Logger log = LoggerFactory.getLogger(TaskWorker.class);

	private final TaskQueue queue;

	private final Map<String, TaskHandler> handlers;

	private final TransactionTemplate transaction;

	TaskWorker(TaskQueue queue, List<TaskHandler> handlers, TransactionTemplate transaction) {
		this.queue = queue;
		this.handlers = handlers.stream().collect(Collectors.toMap(TaskHandler::type, Function.identity()));
		this.transaction = transaction;
	}

	/** Does the next task, if there is one. Returns false when the queue has nothing ready. */
	public boolean runNext() {
		Optional<Task> claimed = queue.claim();
		claimed.ifPresent(this::run);
		return claimed.isPresent();
	}

	private void run(Task task) {
		TaskHandler handler = handlers.get(task.type());
		if (handler == null) {
			throw new IllegalStateException("No handler for task type " + task.type());
		}
		if (task.attempts() > MAX_ATTEMPTS) {
			// Only happens when the app keeps dying partway through this task.
			fail(task, handler, "crashed_repeatedly");
			return;
		}
		try {
			Runnable save = handler.work(task);
			boolean saved = Boolean.TRUE.equals(transaction.execute((status) -> {
				if (!queue.complete(task)) {
					return false;
				}
				save.run();
				return true;
			}));
			log.info("Task {} ({}) {}", task.id(), task.type(), saved ? "done" : "was taken over, result dropped");
		}
		catch (TaskException ex) {
			retryOrFail(task, handler, ex.getCode(), ex.isRetryable());
		}
		catch (RuntimeException ex) {
			log.error("Task {} ({}) hit an unexpected error", task.id(), task.type(), ex);
			retryOrFail(task, handler, "unexpected_error", true);
		}
	}

	private void retryOrFail(Task task, TaskHandler handler, String error, boolean retryable) {
		if (retryable && task.attempts() < MAX_ATTEMPTS) {
			var delay = Backoff.delay(task.attempts(), ThreadLocalRandom.current().nextDouble());
			queue.retryAfter(task, delay, error);
			log.warn("Task {} ({}) attempt {} failed: {}. Trying again in {} ms", task.id(), task.type(),
					task.attempts(), error, delay.toMillis());
		}
		else {
			fail(task, handler, error);
		}
	}

	private void fail(Task task, TaskHandler handler, String error) {
		transaction.executeWithoutResult((status) -> {
			if (queue.fail(task, error)) {
				handler.onFailed(task);
			}
		});
		log.warn("Task {} ({}) failed for good: {}", task.id(), task.type(), error);
	}

}
