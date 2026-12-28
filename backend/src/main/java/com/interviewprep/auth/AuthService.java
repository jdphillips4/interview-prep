package com.interviewprep.auth;

import com.interviewprep.common.ApiError;
import com.interviewprep.common.ApiException;
import com.interviewprep.user.User;
import com.interviewprep.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

	/** bcrypt can't use more than 72 bytes. That is fewer than 72 characters with accents or emoji. */
	private static final int MAX_PASSWORD_BYTES = 72;

	private final UserRepository users;

	private final PasswordEncoder passwordEncoder;

	private final AuthenticationManager authenticationManager;

	private final AuthRateLimiter rateLimiter;

	private final Clock clock;

	AuthService(UserRepository users, PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager,
			AuthRateLimiter rateLimiter, Clock clock) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.authenticationManager = authenticationManager;
		this.rateLimiter = rateLimiter;
		this.clock = clock;
	}

	/** Creates the account and returns it already logged in. */
	public Authentication signup(SignupRequest request, String address) {
		rateLimiter.checkSignup(address);
		if (request.password().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
			throw ApiException.invalidField("password", "Use a shorter password (72 characters or fewer).");
		}
		User user = new User(normalize(request.email()), passwordEncoder.encode(request.password()), clock.instant());
		try {
			users.saveAndFlush(user);
		}
		catch (DataIntegrityViolationException ex) {
			// Letting the database decide also covers two signups at the same moment.
			if (String.valueOf(ex.getMessage()).contains("uq_users_email")) {
				throw new ApiException(HttpStatus.CONFLICT,
						ApiError.of("email_taken", "An account with this email already exists."));
			}
			throw ex;
		}
		CurrentUser currentUser = new CurrentUser(user);
		currentUser.eraseCredentials();
		return UsernamePasswordAuthenticationToken.authenticated(currentUser, null, currentUser.getAuthorities());
	}

	public Authentication login(LoginRequest request, String address) {
		String email = normalize(request.email());
		rateLimiter.checkLogin(address, email);
		try {
			Authentication authentication = authenticationManager
				.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(email, request.password()));
			rateLimiter.loginSucceeded(address, email);
			return authentication;
		}
		catch (BadCredentialsException ex) {
			// The same message for a wrong password and an unknown email.
			throw new ApiException(HttpStatus.UNAUTHORIZED,
					ApiError.of("invalid_credentials", "Email or password is incorrect."));
		}
	}

	/** The database also deletes the user's jobs and resume, through ON DELETE CASCADE. */
	public void deleteAccount(Long userId) {
		users.deleteById(userId);
	}

	private static String normalize(String email) {
		return email.toLowerCase(Locale.ROOT);
	}

}
