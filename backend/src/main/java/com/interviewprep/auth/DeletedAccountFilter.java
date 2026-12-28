package com.interviewprep.auth;

import com.interviewprep.user.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Ends sessions whose account is gone. Someone can delete their account on a laptop while still
 * logged in on a phone, and the phone's session would otherwise keep working. Costs one quick query
 * per logged-in request.
 */
class DeletedAccountFilter extends OncePerRequestFilter {

	private final UserRepository users;

	private final LoginSessions loginSessions;

	DeletedAccountFilter(UserRepository users, LoginSessions loginSessions) {
		this.users = users;
		this.loginSessions = loginSessions;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof CurrentUser user
				&& !users.existsById(user.getId())) {
			loginSessions.end(request, response);
		}
		chain.doFilter(request, response);
	}

}
