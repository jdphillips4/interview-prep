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

	private final JobSkillStore jobSkills;

	private final SkillExtractionTask extraction;

	JobService(JobRepository jobs, JobSkillStore jobSkills, SkillExtractionTask extraction, Clock clock) {
		this.jobs = jobs;
		this.jobSkills = jobSkills;
		this.extraction = extraction;
		this.clock = clock;
	}

	/** One transaction saves the job and its task, so a job can never be left without one. */
	@Transactional
	public JobResponse create(Long userId, CreateJobRequest request) {
		if (jobs.countByUserId(userId) >= MAX_JOBS_PER_USER) {
			throw new ApiException(HttpStatus.CONFLICT, ApiError.of("job_limit_reached",
					"You can save up to " + MAX_JOBS_PER_USER + " jobs. Delete one to add another."));
		}
		JobPosting job = new JobPosting(userId, request.title(), request.company(), request.description(),
				clock.instant());
		jobs.save(job);
		extraction.enqueue(job.getId(), userId);
		return JobResponse.from(job, List.of());
	}

	@Transactional(readOnly = true)
	public List<JobSummary> list(Long userId) {
		return jobs.findSummaries(userId);
	}

	@Transactional(readOnly = true)
	public JobResponse get(Long userId, Long jobId) {
		JobPosting job = jobs.findByIdAndUserId(jobId, userId).orElseThrow(ApiException::notFound);
		return JobResponse.from(job, jobSkills.list(jobId));
	}

	/** Tries a failed job again. Does nothing if it isn't failed, so a double click is harmless. */
	@Transactional
	public JobResponse retry(Long userId, Long jobId) {
		if (jobs.changeStatus(jobId, userId, JobStatus.FAILED, JobStatus.PROCESSING) == 1) {
			extraction.enqueue(jobId, userId);
		}
		return get(userId, jobId);
	}

	@Transactional
	public void delete(Long userId, Long jobId) {
		if (jobs.deleteByIdAndUserId(jobId, userId) == 0) {
			throw ApiException.notFound();
		}
	}

}
