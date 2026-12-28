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

	/** Also turns line breaks and repeated spaces into one space, for short text such as names. */
	public static String cleanLine(String text) {
		return (text == null) ? null : clean(text.replaceAll("[\\s\\u00a0]+", " "));
	}

}
