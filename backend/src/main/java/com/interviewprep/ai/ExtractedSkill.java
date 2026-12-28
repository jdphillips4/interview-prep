package com.interviewprep.ai;

/** A skill that passed our checks. */
public record ExtractedSkill(String name, String category, Importance importance, String evidence) {

	public enum Importance {

		REQUIRED, NICE_TO_HAVE

	}

}
