package com.interviewprep.card;

/**
 * A skill someone wants cards for.
 * @param verified whether its cards may be shared. An unverified name came from someone's private
 * posting or typing, so its cards belong only to them.
 */
public record DeckSkill(long id, boolean verified) {
}
