package com.interviewprep.job;

import java.time.Instant;

public record JobResponse(Long id, String title, String company, String description, Instant createdAt) {

	static JobResponse from(JobPosting job) {
		return new JobResponse(job.getId(), job.getTitle(), job.getCompany(), job.getDescription(),
				job.getCreatedAt());
	}

	/** Keeps the job text out of the logs. */
	@Override
	public String toString() {
		return "JobResponse[id=" + id + "]";
	}

}
