package com.ajadhav.finsight.auth.validator;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordRuleTests {

	@Test
	void needsTwelveCharacters() {
		assertThat(PasswordRule.violation(null)).isPresent();
		assertThat(PasswordRule.violation("a".repeat(11))).hasValue("must be at least 12 characters");
		assertThat(PasswordRule.violation("a".repeat(12))).isEmpty();
	}

	@Test
	void allowsWhatBcryptCanHash() {
		assertThat(PasswordRule.violation("a".repeat(72))).isEmpty();
		assertThat(PasswordRule.violation("a".repeat(73))).isPresent();
		// Three bytes each in UTF-8.
		assertThat(PasswordRule.violation("₹".repeat(24))).isEmpty();
		assertThat(PasswordRule.violation("₹".repeat(25))).isPresent();
	}

}
