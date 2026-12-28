package com.interviewprep.card;

import com.interviewprep.common.PastedText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCardRequest(
		@NotBlank(message = "Enter a skill.") @Size(max = 60, message = "Use 60 characters or fewer.") String skill,
		@NotBlank(message = "Enter a question.") @Size(max = 500,
				message = "Use 500 characters or fewer.") String question,
		@NotBlank(message = "Enter an answer.") @Size(max = 2000,
				message = "Use 2,000 characters or fewer.") String answer) {

	public CreateCardRequest {
		skill = PastedText.cleanLine(skill);
		question = PastedText.clean(question);
		answer = PastedText.clean(answer);
	}

	/** Keeps private cards out of the logs. */
	@Override
	public String toString() {
		return "CreateCardRequest[hidden]";
	}

}
