package com.interviewprep.auth;

import com.interviewprep.common.ApiError;
import com.interviewprep.common.ApiException;
import java.time.Clock;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Slows down password guessing and mass signups. */
@Component
class AuthRateLimiter {

	static final int LOGINS_PER_ACCOUNT = 5;

	static final int ATTEMPTS_PER_ADDRESS = 50;

	private static final Duration WINDOW = Duration.ofMinutes(15);

	private final AttemptLimiter perAccount;

	private final AttemptLimiter perAddress;

	AuthRateLimiter(Clock clock) {
		this.perAccount = new AttemptLimiter(LOGINS_PER_ACCOUNT, WINDOW, clock);
		this.perAddress = new AttemptLimiter(ATTEMPTS_PER_ADDRESS, WINDOW, clock);
	}

	void checkSignup(String address) {
		require(perAddress.tryAcquire(address));
	}

	/** The account key includes the address, so a stranger can't lock someone out of their account. */
	void checkLogin(String address, String email) {
		require(perAddress.tryAcquire(address) && perAccount.tryAcquire(accountKey(address, email)));
	}

	void loginSucceeded(String address, String email) {
		perAccount.reset(accountKey(address, email));
	}

	void clear() {
		perAccount.clear();
		perAddress.clear();
	}

	private static String accountKey(String address, String email) {
		return address + "|" + email;
	}

	private static void require(boolean allowed) {
		if (!allowed) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
					ApiError.of("too_many_attempts", "Too many attempts. Wait 15 minutes and try again."));
		}
	}

}
