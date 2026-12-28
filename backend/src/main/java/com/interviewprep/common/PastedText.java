package com.interviewprep.common;

/** Tidies text that people type or paste. */
public final class PastedText {

	private PastedText() {
	}

	/**
	 * Trims the ends and removes null characters, which PDFs sometimes contain and Postgres can't
	 * store.
	 */
	public static String clean(String text) {
		return (text == null) ? null : text.replace("\0", "").strip();
	}

}
