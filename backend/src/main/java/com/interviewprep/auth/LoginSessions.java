package com.interviewprep.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/** Remembers a logged-in user in the session, so later requests know who they are. */
@Component
class LoginSessions {

	private final SecurityContextRepository contexts;

	LoginSessions(SecurityContextRepository contexts) {
		this.contexts = contexts;
	}

	void start(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
		// A new session id at login stops session fixation, where an attacker plants an id they
		// know and waits for the victim to log in with it.
		if (request.getSession(false) != null) {
			request.changeSessionId();
		}
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		contexts.saveContext(context, request, response);
	}

	void end(HttpServletRequest request, HttpServletResponse response) {
		new SecurityContextLogoutHandler().logout(request, response, null);
	}

}
