package com.interviewprep.auth;

import com.interviewprep.user.User;
import com.interviewprep.user.UserResponse;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** The logged-in user, as Spring Security keeps it in the session. */
public class CurrentUser implements UserDetails, CredentialsContainer {

	private final Long id;

	private final String email;

	private String passwordHash;

	CurrentUser(User user) {
		this.id = user.getId();
		this.email = user.getEmail();
		this.passwordHash = user.getPasswordHash();
	}

	public Long getId() {
		return id;
	}

	public UserResponse toResponse() {
		return new UserResponse(id, email);
	}

	@Override
	public String getUsername() {
		return email;
	}

	@Override
	public String getPassword() {
		return passwordHash;
	}

	/** Every user has the same permissions, so there are no roles. */
	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of();
	}

	/** Spring calls this after checking the password, so the hash isn't kept in the session. */
	@Override
	public void eraseCredentials() {
		passwordHash = null;
	}

}
