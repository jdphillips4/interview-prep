package com.interviewprep.task;

/** A task failed in a way we expected could happen. */
public class TaskException extends RuntimeException {

	private final String code;

	private final boolean retryable;

	/** @param code a short fixed name. It's saved and logged, so it must never contain user text. */
	public TaskException(String code, boolean retryable, Throwable cause) {
		super(code, cause);
		this.code = code;
		this.retryable = retryable;
	}

	public String getCode() {
		return code;
	}

	public boolean isRetryable() {
		return retryable;
	}

}
