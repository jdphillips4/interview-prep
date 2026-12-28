package com.interviewprep.job;

import com.interviewprep.card.CardProgress;

/**
 * A skill the job asks for.
 * @param evidence the words in the posting that show it, or null if the user added the skill
 * @param cardCount how many cards the user has for it
 */
public record JobSkillResponse(long id, String name, String category, String importance, String evidence,
		int cardCount, CardProgress.Status cardStatus) {
}
