package com.interviewprep.ai;

import com.interviewprep.task.TaskException;

/** An AI call failed. */
public class AiException extends TaskException {

	private AiException(String code, boolean retryable, Throwable cause) {
		super(code, retryable, cause);
	}

	/** No answer: a timeout, or nothing is listening. */
	static AiException unavailable(Throwable cause) {
		return new AiException("ai_unavailable", true, cause);
	}

	/** Rate limits and server errors may clear up. Other error codes mean our request is wrong. */
	static AiException forStatus(int status) {
		return new AiException("ai_status_" + status, status == 429 || status == 408 || status >= 500, null);
	}

	/** The AI declined to answer. Asking the same thing again costs money and won't help. */
	static AiException refused() {
		return new AiException("ai_refused", false, null);
	}

	/** The answer wasn't in the format we asked for. The next answer may be fine. */
	static AiException badOutput() {
		return new AiException("ai_bad_output", true, null);
	}

}
