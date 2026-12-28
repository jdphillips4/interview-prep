package com.interviewprep.job;

import com.interviewprep.card.CardProgress;
import com.interviewprep.card.DeckService;
import com.interviewprep.common.ApiError;
import com.interviewprep.common.ApiException;
import com.interviewprep.usage.DailyLimits;
import java.time.Clock;
import java.util.List;
import java.util.Map;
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

	private final DeckService decks;

	private final DailyLimits limits;

	JobService(JobRepository jobs, JobSkillStore jobSkills, SkillExtractionTask extraction, DeckService decks,
			DailyLimits limits, Clock clock) {
		this.jobs = jobs;
		this.jobSkills = jobSkills;
		this.extraction = extraction;
		this.decks = decks;
		this.limits = limits;
		this.clock = clock;
	}

	/** One transaction saves the job and its task, so a job can never be left without one. */
	@Transactional
	public JobResponse create(Long userId, CreateJobRequest request) {
		if (jobs.countByUserId(userId) >= MAX_JOBS_PER_USER) {
			throw new ApiException(HttpStatus.CONFLICT, ApiError.of("job_limit_reached",
					"You can save up to " + MAX_JOBS_PER_USER + " jobs. Delete one to add another."));
		}
		limits.useJob(userId);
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
		List<JobSkill> skills = jobSkills.list(jobId);
		Map<Long, CardProgress> cards = decks.progress(userId, skills.stream().map(JobSkill::toDeckSkill).toList());
		return JobResponse.from(job, skills.stream().map((skill) -> skill.toResponse(cards.get(skill.id()))).toList());
	}

	/** Saves the user's corrected skills and starts making cards for them, all or nothing. */
	@Transactional
	public JobResponse confirmSkills(Long userId, Long jobId, ConfirmSkillsRequest request) {
		if (jobs.markReady(jobId, userId) == 0) {
			jobs.findByIdAndUserId(jobId, userId).orElseThrow(ApiException::notFound);
			throw new ApiException(HttpStatus.CONFLICT, ApiError.of("job_processing",
					"We're still finding the skills for this job. Try again when that's done."));
		}
		jobSkills.confirm(jobId, request.skills());
		addCards(userId, jobId);
		return get(userId, jobId);
	}

	/**
	 * Tries again to find skills, or to make cards for a job that's ready. Only failed work restarts,
	 * so a double click is harmless.
	 */
	@Transactional
	public JobResponse retry(Long userId, Long jobId) {
		if (jobs.changeStatus(jobId, userId, JobStatus.FAILED, JobStatus.PROCESSING) == 1) {
			limits.useRetry(userId);
			extraction.enqueue(jobId, userId);
		}
		else if (jobs.changeStatus(jobId, userId, JobStatus.READY, JobStatus.READY) == 1) {
			addCards(userId, jobId);
		}
		return get(userId, jobId);
	}

	private void addCards(Long userId, Long jobId) {
		decks.addSkills(userId, jobSkills.list(jobId).stream().map(JobSkill::toDeckSkill).toList());
	}

	@Transactional
	public void delete(Long userId, Long jobId) {
		if (jobs.deleteByIdAndUserId(jobId, userId) == 0) {
			throw ApiException.notFound();
		}
	}

}
