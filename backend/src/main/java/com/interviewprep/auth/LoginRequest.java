package com.interviewprep.auth;

import com.interviewprep.common.PastedText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
		@NotBlank(message = "Enter your email.") @Size(max = 254,
				message = "Use an email of 254 characters or fewer.") String email,
		@NotBlank(message = "Enter your password.") @Size(max = 200,
				message = "That password is too long.") String password) {

	/** Runs before validation. */
	public LoginRequest {
		email = PastedText.clean(email);
	}

	/** Replaces the default, which would print the password if this were ever logged. */
	@Override
	public String toString() {
		return "LoginRequest[hidden]";
	}

}
