package com.interviewprep.user;

import com.interviewprep.auth.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeController {

	/** The user comes from the session, never from the request, so nobody can ask for someone else. */
	@GetMapping
	public UserResponse me(@AuthenticationPrincipal CurrentUser user) {
		return user.toResponse();
	}

}
