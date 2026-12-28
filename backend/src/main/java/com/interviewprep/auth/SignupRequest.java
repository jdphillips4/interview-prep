package com.interviewprep.auth;

import com.interviewprep.common.PastedText;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SignupRequest(
		@NotBlank(message = "Enter your email.") @Email(message = "Enter a valid email address.") @Size(max = 254,
				message = "Use an email of 254 characters or fewer.") String email,
		@NotNull(message = "Enter a password.") @Size(min = 8,
				message = "Use at least 8 characters.") String password) {

	/** Runs before validation. */
	public SignupRequest {
		email = PastedText.clean(email);
	}

	/** Replaces the default, which would print the password if this were ever logged. */
	@Override
	public String toString() {
		return "SignupRequest[hidden]";
	}

}
