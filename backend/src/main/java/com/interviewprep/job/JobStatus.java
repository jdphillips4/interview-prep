package com.interviewprep.job;

public enum JobStatus {

	/** The worker is finding skills. */
	PROCESSING,

	/** Skills were found and the user should check them. */
	NEEDS_REVIEW,

	/** The user confirmed the skills. */
	READY,

	/** Finding skills failed. The user can try again. */
	FAILED

}
