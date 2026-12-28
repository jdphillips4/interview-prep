package com.interviewprep.job;

import com.interviewprep.auth.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

	private final JobService jobService;

	JobController(JobService jobService) {
		this.jobService = jobService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public JobResponse create(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody CreateJobRequest body) {
		return jobService.create(user.getId(), body);
	}

	@GetMapping
	public List<JobSummary> list(@AuthenticationPrincipal CurrentUser user) {
		return jobService.list(user.getId());
	}

	@GetMapping("/{id}")
	public JobResponse get(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
		return jobService.get(user.getId(), id);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
		jobService.delete(user.getId(), id);
	}

}
