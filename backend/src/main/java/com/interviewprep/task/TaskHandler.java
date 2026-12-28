package com.interviewprep.task;

/** Knows how to do one type of task. */
public interface TaskHandler {

	String type();

	/**
	 * Does the slow part, such as calling the AI, with no transaction open. Returns the database
	 * changes to make. The worker runs those in the same transaction that marks the task done, so
	 * either both happen or neither does.
	 */
	Runnable work(Task task);

	/** Called in the transaction that marks the task failed for good. */
	void onFailed(Task task);

}
