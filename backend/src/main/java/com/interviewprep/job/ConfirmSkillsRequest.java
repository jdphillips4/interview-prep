package com.interviewprep.job;

import com.interviewprep.ai.ExtractedSkill.Importance;
import com.interviewprep.common.PastedText;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** The user's final list of skills for a job. It replaces whatever was there. */
public record ConfirmSkillsRequest(@NotEmpty(message = "Add at least one skill.") @Size(max = 40,
		message = "Use 40 skills or fewer.") List<@NotNull @Valid Skill> skills) {

	public record Skill(
			@NotBlank(message = "Enter a skill name.") @Size(max = 60,
					message = "Use 60 characters or fewer.") String name,
			@NotNull(message = "Choose how important it is.") Importance importance) {

		public Skill {
			name = PastedText.cleanLine(name);
		}

	}

}
