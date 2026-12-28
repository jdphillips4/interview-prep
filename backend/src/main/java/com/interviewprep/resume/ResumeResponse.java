package com.interviewprep.resume;

import java.time.Instant;

public record ResumeResponse(String content, Instant updatedAt) {

	/** Keeps the resume out of the logs. */
	@Override
	public String toString() {
		return "ResumeResponse[hidden]";
	}

}
