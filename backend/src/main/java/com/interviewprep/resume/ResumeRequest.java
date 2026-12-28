package com.interviewprep.resume;

import com.interviewprep.common.PastedText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResumeRequest(@NotBlank(message = "Paste your resume.") @Size(max = 20_000,
		message = "Use 20,000 characters or fewer.") String content) {

	/** Runs before validation, so the limit applies to the cleaned text. */
	public ResumeRequest {
		content = PastedText.clean(content);
	}

	/** Keeps the resume out of the logs. */
	@Override
	public String toString() {
		return "ResumeRequest[hidden]";
	}

}
