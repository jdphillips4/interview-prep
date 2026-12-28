package com.interviewprep.usage;

import com.interviewprep.common.ApiError;
import com.interviewprep.common.ApiException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Caps how much AI work a user can start each day, because a hosted AI costs money per call. */
@Service
public class DailyLimits {

	private final JdbcClient jdbc;

	private final Clock clock;

	private final int jobs;

	private final int retries;

	private final int cardSkills;

	DailyLimits(JdbcClient jdbc, Clock clock, @Value("${app.limits.jobs-per-day}") int jobs,
			@Value("${app.limits.retries-per-day}") int retries,
			@Value("${app.limits.card-skills-per-day}") int cardSkills) {
		this.jdbc = jdbc;
		this.clock = clock;
		this.jobs = jobs;
		this.retries = retries;
		this.cardSkills = cardSkills;
	}

	public void useJob(long userId) {
		use(userId, "JOB", 1, jobs, "You can add " + jobs + " jobs a day. Try again tomorrow.");
	}

	public void useRetry(long userId) {
		use(userId, "RETRY", 1, retries, "You've used today's " + retries + " retries. Try again tomorrow.");
	}

	/** @param count how many skills need the AI to write new cards */
	public void useCards(long userId, int count) {
		if (count > 0) {
			use(userId, "CARDS", count, cardSkills, "You can get new cards for " + cardSkills
					+ " skills a day. Remove some skills, or try again tomorrow.");
		}
	}

	/**
	 * Checks and counts in one statement, so requests at the same moment can't both take the last
	 * one. It joins the caller's transaction, so work that fails to save isn't counted.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	void use(long userId, String kind, int count, int limit, String message) {
		boolean allowed = count <= limit && jdbc.sql("""
				INSERT INTO ai_usage (user_id, used_on, kind, used) VALUES (:userId, :today, :kind, :count)
				ON CONFLICT (user_id, used_on, kind) DO UPDATE SET used = ai_usage.used + excluded.used
				WHERE ai_usage.used + excluded.used <= :limit
				""")
			.param("userId", userId)
			.param("today", LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC))
			.param("kind", kind)
			.param("count", count)
			.param("limit", limit)
			.update() == 1;
		if (!allowed) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, ApiError.of("daily_limit_reached", message));
		}
	}

}
