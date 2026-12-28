package com.interviewprep.job;

import com.interviewprep.card.CardProgress;
import com.interviewprep.card.DeckSkill;

/** A row of job_skills with its skill. */
record JobSkill(long id, String name, String category, boolean verified, String importance, String evidence) {

	DeckSkill toDeckSkill() {
		return new DeckSkill(id, verified);
	}

	JobSkillResponse toResponse(CardProgress cards) {
		return new JobSkillResponse(id, name, category, importance, evidence, cards.count(), cards.status());
	}

}
