package com.interviewprep.task;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Keeps the worker running in the background. Turned off in tests. */
@Configuration
@EnableScheduling
@ConditionalOnBooleanProperty("app.worker.enabled")
class WorkerSchedule {

	private final TaskWorker worker;

	private volatile boolean stopping;

	WorkerSchedule(TaskWorker worker, @Value("${app.worker.lock-duration}") Duration lockDuration,
			@Value("${app.ai.timeout}") Duration aiTimeout) {
		if (lockDuration.compareTo(aiTimeout) <= 0) {
			throw new IllegalStateException("app.worker.lock-duration must be longer than app.ai.timeout. "
					+ "Otherwise a second worker could start a task that is still running.");
		}
		this.worker = worker;
	}

	/** Does everything that's ready, then checks again a second later. */
	@Scheduled(fixedDelayString = "${app.worker.poll-interval}")
	void drainQueue() {
		while (!stopping && worker.runNext()) {
			// Keep going until the queue is empty.
		}
	}

	/** Don't start another task while the app is shutting down. */
	@EventListener(ContextClosedEvent.class)
	void stop() {
		stopping = true;
	}

}
