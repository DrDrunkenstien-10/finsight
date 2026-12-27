package com.ajadhav.finsight.auth.cli;

import com.ajadhav.finsight.auth.service.AuthService;
import com.ajadhav.finsight.auth.validator.PasswordRule;
import java.io.Console;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * The administrator's command for a forgotten password (AUTH-10). Exits with 1
 * if nothing was changed.
 */
@Component
@Profile("reset-password")
public class ResetPasswordRunner implements ApplicationRunner, ExitCodeGenerator {

	private final AuthService auth;

	private int exitCode = 1;

	public ResetPasswordRunner(AuthService auth) {
		this.auth = auth;
	}

	@Override
	public void run(ApplicationArguments args) {
		Console console = System.console();
		if (console == null) {
			System.err.println("No terminal to read the password from. With Docker, use \"docker exec -it\".");
			return;
		}
		reset(prompt -> console.readPassword("%s", prompt));
	}

	@Override
	public int getExitCode() {
		return exitCode;
	}

	/**
	 * @param prompt shows a prompt and returns what was typed, or null at the end
	 *               of input
	 */
	void reset(Function<String, char[]> prompt) {
		if (auth.isSetupRequired()) {
			System.err.println("There is no user yet. Open the app to complete setup.");
			return;
		}
		char[] password = prompt.apply("New password: ");
		char[] repeated = prompt.apply("Repeat new password: ");
		if (password == null || !Arrays.equals(password, repeated)) {
			System.err.println("The passwords don't match. Nothing was changed.");
			return;
		}
		Optional<String> violation = PasswordRule.violation(new String(password));
		if (violation.isPresent()) {
			System.err.println("The password " + violation.get() + ". Nothing was changed.");
			return;
		}
		String username = auth.resetPassword(new String(password)).orElseThrow();
		System.out.println("Password changed for " + username + ". Existing sessions are signed out.");
		exitCode = 0;
	}
}
