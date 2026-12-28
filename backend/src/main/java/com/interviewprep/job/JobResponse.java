package com.interviewprep.job;

import java.time.Instant;
import java.util.List;

public record JobResponse(Long id, String title, String company, String description, Instant createdAt,
		JobStatus status, List<JobSkillResponse> skills) {

	static JobResponse from(JobPosting job, List<JobSkillResponse> skills) {
		return new JobResponse(job.getId(), job.getTitle(), job.getCompany(), job.getDescription(),
				job.getCreatedAt(), job.getStatus(), skills);
	}

	/** Keeps the job text out of the logs. */
	@Override
	public String toString() {
		return "JobResponse[id=" + id + "]";
	}

}
