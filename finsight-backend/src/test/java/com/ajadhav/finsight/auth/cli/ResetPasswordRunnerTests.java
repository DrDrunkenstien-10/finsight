package com.ajadhav.finsight.auth.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ajadhav.finsight.auth.service.AuthService;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ResetPasswordRunnerTests {

	private final AuthService auth = mock(AuthService.class);

	private final ResetPasswordRunner runner = new ResetPasswordRunner(auth);

	@Test
	void changesThePassword() {
		when(auth.resetPassword("new password 1")).thenReturn(Optional.of("asha"));
		type("new password 1", "new password 1");
		assertThat(runner.getExitCode()).isZero();
	}

	@Test
	void refusesDifferentPasswords() {
		type("new password 1", "new password 2");
		assertNothingChanged();
	}

	@Test
	void refusesAWeakPassword() {
		type("short", "short");
		assertNothingChanged();
	}

	@Test
	void refusesBeforeSetup() {
		when(auth.isSetupRequired()).thenReturn(true);
		type("new password 1", "new password 1");
		assertNothingChanged();
	}

	private void type(String... lines) {
		Iterator<String> input = List.of(lines).iterator();
		runner.reset(prompt -> input.next().toCharArray());
	}

	private void assertNothingChanged() {
		assertThat(runner.getExitCode()).isEqualTo(1);
		verify(auth, never()).resetPassword(any());
	}

}
