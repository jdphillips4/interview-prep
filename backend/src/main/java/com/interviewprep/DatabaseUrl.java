package com.interviewprep;

import java.net.URI;
import java.util.Map;

/** Splits the single database address that hosts provide into the separate settings we use. */
final class DatabaseUrl {

	private DatabaseUrl() {
	}

	/** @param url such as postgresql://user:password@host:5432/name, or null if there isn't one */
	static Map<String, Object> toSettings(String url) {
		if (url == null || url.isBlank()) {
			return Map.of();
		}
		try {
			URI uri = URI.create(url.strip());
			String[] login = uri.getRawUserInfo().split(":", 2);
			return Map.of("DB_HOST", uri.getHost(), "DB_PORT", (uri.getPort() == -1) ? 5432 : uri.getPort(), "DB_NAME",
					uri.getPath().substring(1), "DB_USER", decode(login[0]), "DB_PASSWORD", decode(login[1]));
		}
		catch (RuntimeException ex) {
			// Not passing on the cause, because its message can contain the password.
			throw new IllegalArgumentException("DATABASE_URL must look like postgresql://user:password@host:5432/name");
		}
	}

	private static String decode(String text) {
		// Unlike URLDecoder, this leaves a plus sign alone.
		return URI.create("x:/" + text).getPath().substring(1);
	}

}
