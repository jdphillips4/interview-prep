package com.interviewprep.resume;

import com.interviewprep.auth.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/resume")
public class ResumeController {

	private final ResumeService resumeService;

	ResumeController(ResumeService resumeService) {
		this.resumeService = resumeService;
	}

	@GetMapping
	public ResumeResponse get(@AuthenticationPrincipal CurrentUser user) {
		return resumeService.get(user.getId());
	}

	@PutMapping
	public ResumeResponse save(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody ResumeRequest body) {
		return resumeService.save(user.getId(), body);
	}

	@DeleteMapping
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal CurrentUser user) {
		resumeService.delete(user.getId());
	}

}
