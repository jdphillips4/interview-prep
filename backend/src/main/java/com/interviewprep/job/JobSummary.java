package com.interviewprep.job;

import java.time.Instant;

/** One line in the job list. */
public record JobSummary(Long id, String title, String company, Instant createdAt, JobStatus status) {
}
