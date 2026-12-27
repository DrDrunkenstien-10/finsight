package com.ajadhav.finsight.auth.validator;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

/** The rule for new passwords (AUTH-2), shared by the API and the reset command. */
public final class PasswordRule {

	private static final int MIN_CHARACTERS = 12;

	/** BCrypt ignores everything after 72 bytes, and Spring's encoder rejects longer passwords. */
	private static final int MAX_BYTES = 72;

	private PasswordRule() {
	}

	/** Returns what is wrong with the password, or empty if it is acceptable. */
	public static Optional<String> violation(String password) {
		if (password == null || password.length() < MIN_CHARACTERS) {
			return Optional.of("must be at least " + MIN_CHARACTERS + " characters");
		}
		if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
			return Optional.of("must be at most " + MAX_BYTES + " bytes (72 English characters)");
		}
		return Optional.empty();
	}

}
