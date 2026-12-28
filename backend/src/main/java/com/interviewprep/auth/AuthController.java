package com.interviewprep.auth;

import com.interviewprep.user.UserResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Signup and login. Logout is handled by Spring Security; see SecurityConfig. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;

	private final LoginSessions loginSessions;

	AuthController(AuthService authService, LoginSessions loginSessions) {
		this.authService = authService;
		this.loginSessions = loginSessions;
	}

	@PostMapping("/signup")
	@ResponseStatus(HttpStatus.CREATED)
	public UserResponse signup(@Valid @RequestBody SignupRequest body, HttpServletRequest request,
			HttpServletResponse response) {
		return startSession(authService.signup(body, request.getRemoteAddr()), request, response);
	}

	@PostMapping("/login")
	public UserResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request,
			HttpServletResponse response) {
		return startSession(authService.login(body, request.getRemoteAddr()), request, response);
	}

	private UserResponse startSession(Authentication authentication, HttpServletRequest request,
			HttpServletResponse response) {
		loginSessions.start(authentication, request, response);
		return ((CurrentUser) authentication.getPrincipal()).toResponse();
	}

}
