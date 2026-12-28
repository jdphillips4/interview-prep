package com.interviewprep.job;

import com.interviewprep.ai.ExtractedSkill;
import com.interviewprep.ai.SkillExtractor;
import com.interviewprep.task.Task;
import com.interviewprep.task.TaskHandler;
import com.interviewprep.task.TaskQueue;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** The background task that finds the skills in one job posting. */
@Component
class SkillExtractionTask implements TaskHandler {

	private static final String TYPE = "extract_skills";

	/** The worker has no logged-in user, so the task carries the owner's id for the ownership check. */
	private record Payload(long jobId, long userId) {
	}

	private final TaskQueue queue;

	private final JobRepository jobs;

	private final JobSkillStore jobSkills;

	private final SkillExtractor extractor;

	private final JsonMapper json;

	SkillExtractionTask(TaskQueue queue, JobRepository jobs, JobSkillStore jobSkills, SkillExtractor extractor,
			JsonMapper json) {
		this.queue = queue;
		this.jobs = jobs;
		this.jobSkills = jobSkills;
		this.extractor = extractor;
		this.json = json;
	}

	void enqueue(long jobId, long userId) {
		queue.enqueue(TYPE, TYPE + ":job:" + jobId, json.writeValueAsString(new Payload(jobId, userId)));
	}

	@Override
	public String type() {
		return TYPE;
	}

	@Override
	public Runnable work(Task task) {
		Payload payload = json.readValue(task.payload(), Payload.class);
		Optional<JobPosting> job = jobs.findByIdAndUserId(payload.jobId(), payload.userId());
		if (job.isEmpty()) {
			// Deleted while waiting in the queue, so there's nothing to do.
			return () -> {
			};
		}
		List<ExtractedSkill> skills = extractor.extract(job.get().getTitle(), job.get().getDescription());
		return () -> {
			// Updating first locks the job row. If it was deleted during the AI call, this updates nothing.
			if (setStatus(payload, JobStatus.NEEDS_REVIEW)) {
				jobSkills.replace(payload.jobId(), skills);
			}
		};
	}

	@Override
	public void onFailed(Task task) {
		setStatus(json.readValue(task.payload(), Payload.class), JobStatus.FAILED);
	}

	/** Only from PROCESSING, so a late result can't undo something the user has done since. */
	private boolean setStatus(Payload payload, JobStatus status) {
		return jobs.changeStatus(payload.jobId(), payload.userId(), JobStatus.PROCESSING, status) == 1;
	}

}
