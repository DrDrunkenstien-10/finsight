package com.ajadhav.finsight.auth.service;

import com.ajadhav.finsight.auth.repository.AppUserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * The one-time code that proves the person at the setup screen can read the server's log (AUTH-12). It is kept in
 * memory only and changes on every start until setup is complete.
 */
@Service
public class SetupCodeService {

	private static final Logger log = LoggerFactory.getLogger(SetupCodeService.class);

	/** Without characters that are easily confused, such as 0 and O. */
	private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

	private static final int LENGTH = 12;

	private final AppUserRepository users;

	private volatile String code;

	public SetupCodeService(AppUserRepository users) {
		this.users = users;
	}

	/** Logs a new code when the server starts without a user. */
	@EventListener(WebServerInitializedEvent.class)
	public void announce() {
		if (users.count() == 0) {
			log.info("Setup code: {}", issue());
		}
	}

	/** Replaces the code and returns it grouped for reading, for example {@code ABCD-EFGH-JKMN}. */
	String issue() {
		String newCode = new SecureRandom().ints(LENGTH, 0, ALPHABET.length())
			.collect(StringBuilder::new, (text, i) -> text.append(ALPHABET.charAt(i)), StringBuilder::append)
			.toString();
		code = newCode;
		return newCode.replaceAll("(.{4})(?!$)", "$1-");
	}

	/** Compares in constant time, ignoring case, spaces and dashes. */
	boolean matches(String candidate) {
		String expected = code;
		String normalized = candidate.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
		return expected != null && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
				normalized.getBytes(StandardCharsets.UTF_8));
	}

	void discard() {
		code = null;
	}

}
