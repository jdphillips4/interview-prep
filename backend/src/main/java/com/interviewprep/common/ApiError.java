package com.interviewprep.common;

import java.util.Map;

/**
 * The one JSON shape for every API error.
 * @param code a fixed name the frontend can check
 * @param message text that is safe to show to the user
 * @param fields problems with specific form fields, by field name
 */
public record ApiError(String code, String message, Map<String, String> fields) {

	public static ApiError of(String code, String message) {
		return new ApiError(code, message, Map.of());
	}

}
