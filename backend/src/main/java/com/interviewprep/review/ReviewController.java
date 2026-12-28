package com.interviewprep.review;

import com.interviewprep.auth.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

	private final ReviewService reviewService;

	ReviewController(ReviewService reviewService) {
		this.reviewService = reviewService;
	}

	@GetMapping("/due")
	public List<ReviewCardResponse> due(@AuthenticationPrincipal CurrentUser user,
			@RequestParam(required = false) Long jobId) {
		return reviewService.due(user.getId(), jobId);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void submit(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody ReviewRequest body) {
		reviewService.submit(user.getId(), body);
	}

}
