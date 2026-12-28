package com.interviewprep.common;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** Thrown by services when a request can't be completed. The handler turns it into an ApiError. */
public class ApiException extends RuntimeException {

	private final HttpStatus status;

	private final ApiError error;

	public ApiException(HttpStatus status, ApiError error) {
		super(error.code());
		this.status = status;
		this.error = error;
	}

	public static ApiException invalidField(String field, String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, validationError(Map.of(field, message)));
	}

	/** Also used for other people's data, so nobody can tell that it exists. */
	public static ApiException notFound() {
		return new ApiException(HttpStatus.NOT_FOUND, ApiError.of("not_found", "We couldn't find that."));
	}

	static ApiError validationError(Map<String, String> fields) {
		return new ApiError("validation_failed", "Please fix the highlighted fields.", fields);
	}

	public HttpStatus getStatus() {
		return status;
	}

	public ApiError getError() {
		return error;
	}

}
