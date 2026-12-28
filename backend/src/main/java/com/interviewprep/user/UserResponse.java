package com.interviewprep.user;

/** What the API reveals about a user. The password hash is deliberately left out. */
public record UserResponse(Long id, String email) {
}
