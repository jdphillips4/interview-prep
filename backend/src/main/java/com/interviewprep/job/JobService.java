package com.interviewprep.job;

import com.interviewprep.common.ApiError;
import com.interviewprep.common.ApiException;
import java.time.Clock;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobService {

	static final int MAX_JOBS_PER_USER = 50;

	private final JobRepository jobs;

	private final Clock clock;

	JobService(JobRepository jobs, Clock clock) {
		this.jobs = jobs;
		this.clock = clock;
	}

	@Transactional
	public JobResponse create(Long userId, CreateJobRequest request) {
		if (jobs.countByUserId(userId) >= MAX_JOBS_PER_USER) {
			throw new ApiException(HttpStatus.CONFLICT, ApiError.of("job_limit_reached",
					"You can save up to " + MAX_JOBS_PER_USER + " jobs. Delete one to add another."));
		}
		JobPosting job = new JobPosting(userId, request.title(), request.company(), request.description(),
				clock.instant());
		return JobResponse.from(jobs.save(job));
	}

	@Transactional(readOnly = true)
	public List<JobSummary> list(Long userId) {
		return jobs.findSummaries(userId);
	}

	@Transactional(readOnly = true)
	public JobResponse get(Long userId, Long jobId) {
		return jobs.findByIdAndUserId(jobId, userId).map(JobResponse::from).orElseThrow(ApiException::notFound);
	}

	@Transactional
	public void delete(Long userId, Long jobId) {
		if (jobs.deleteByIdAndUserId(jobId, userId) == 0) {
			throw ApiException.notFound();
		}
	}

}
