package com.interviewprep.auth;

import com.interviewprep.user.UserResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeController {

	private final AuthService authService;

	private final LoginSessions loginSessions;

	MeController(AuthService authService, LoginSessions loginSessions) {
		this.authService = authService;
		this.loginSessions = loginSessions;
	}

	/** The user comes from the session, never from the request, so nobody can ask for someone else. */
	@GetMapping
	public UserResponse me(@AuthenticationPrincipal CurrentUser user) {
		return user.toResponse();
	}

	@DeleteMapping
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteAccount(@AuthenticationPrincipal CurrentUser user, HttpServletRequest request,
			HttpServletResponse response) {
		authService.deleteAccount(user.getId());
		loginSessions.end(request, response);
	}

}
