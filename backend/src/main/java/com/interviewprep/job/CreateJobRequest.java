package com.interviewprep.job;

import com.interviewprep.common.PastedText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateJobRequest(
		@NotBlank(message = "Enter the job title.") @Size(max = 200,
				message = "Use 200 characters or fewer.") String title,
		@NotBlank(message = "Enter the company.") @Size(max = 200,
				message = "Use 200 characters or fewer.") String company,
		@NotBlank(message = "Paste the job description.") @Size(max = 20_000,
				message = "Use 20,000 characters or fewer.") String description) {

	/** Runs before validation, so the limits apply to the cleaned text. */
	public CreateJobRequest {
		title = PastedText.clean(title);
		company = PastedText.clean(company);
		description = PastedText.clean(description);
	}

	/** Keeps the job text out of the logs. */
	@Override
	public String toString() {
		return "CreateJobRequest[hidden]";
	}

}
