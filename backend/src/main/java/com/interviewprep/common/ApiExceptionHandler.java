package com.interviewprep.common;

import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Turns exceptions thrown while handling a request into ApiError responses. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	@ExceptionHandler
	ResponseEntity<ApiError> handleApiException(ApiException ex) {
		return ResponseEntity.status(ex.getStatus()).body(ex.getError());
	}

	@ExceptionHandler
	ResponseEntity<ApiError> handleUnexpected(Exception ex) {
		log.error("Unexpected error", ex);
		return ResponseEntity.internalServerError()
			.body(ApiError.of("internal_error", "Something went wrong. Please try again."));
	}

	/** A request body failed its @Valid checks. */
	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		Map<String, String> fields = new TreeMap<>();
		ex.getFieldErrors().forEach((error) -> fields.putIfAbsent(error.getField(), error.getDefaultMessage()));
		return ResponseEntity.status(status).body(ApiException.validationError(fields));
	}

	/** Spring's own errors, such as malformed JSON or an unknown URL. */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		ApiError error = (status.value() == HttpStatus.NOT_FOUND.value())
				? ApiError.of("not_found", "We couldn't find that.")
				: ApiError.of("bad_request", "That request wasn't valid.");
		return ResponseEntity.status(status).headers(headers).body(error);
	}

}
