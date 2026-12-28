package com.interviewprep.skill;

/** The JSON shape the API returns for a skill. */
public record SkillResponse(Long id, String name, String category) {

	static SkillResponse from(Skill skill) {
		return new SkillResponse(skill.getId(), skill.getCanonicalName(), skill.getCategory());
	}

}
