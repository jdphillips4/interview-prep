package com.interviewprep.card;

/** How far along a skill's cards are, for one user. */
public record CardProgress(int count, Status status) {

	public enum Status {

		/** Not asked for yet. */
		NONE,

		GENERATING, READY, FAILED

	}

}
