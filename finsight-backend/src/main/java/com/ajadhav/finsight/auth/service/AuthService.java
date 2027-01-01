package com.ajadhav.finsight.auth.service;

import com.ajadhav.finsight.auth.dto.ChangePasswordRequest;
import com.ajadhav.finsight.auth.dto.LoginRequest;
import com.ajadhav.finsight.auth.dto.SetupRequest;
import com.ajadhav.finsight.auth.exception.SetupAlreadyCompleteException;
import com.ajadhav.finsight.auth.model.AppUser;
import com.ajadhav.finsight.auth.repository.AppUserRepository;
import com.ajadhav.finsight.auth.security.AppUserPrincipal;
import com.ajadhav.finsight.common.exception.InvalidFieldException;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Manages the single login of this install. */
@Service
public class AuthService {

	private static final Logger log = LoggerFactory.getLogger(AuthService.class);

	private final AppUserRepository users;

	private final PasswordEncoder passwordEncoder;

	private final AuthenticationManager authenticationManager;

	private final SetupCodeService setupCodes;

	private final AttemptLimiter limiter;

	public AuthService(AppUserRepository users, PasswordEncoder passwordEncoder,
			AuthenticationManager authenticationManager, SetupCodeService setupCodes, AttemptLimiter limiter) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.authenticationManager = authenticationManager;
		this.setupCodes = setupCodes;
		this.limiter = limiter;
	}

	/** Whether the setup screen still has to be completed (AUTH-1). */
	public boolean isSetupRequired() {
		return users.count() == 0;
	}

	/**
	 * Creates the user. The transaction holds the only database connection, so two requests can't both find the table
	 * empty.
	 */
	@Transactional
	public AppUserPrincipal setUp(SetupRequest request, String ip) {
		if (!isSetupRequired()) {
			throw new SetupAlreadyCompleteException();
		}
		limiter.acquire(ip);
		if (!setupCodes.matches(request.setupCode())) {
			log.warn("Wrong setup code from {}", ip);
			throw new InvalidFieldException("setupCode", "is incorrect");
		}
		AppUser user = users
			.saveAndFlush(new AppUser(request.username(), passwordEncoder.encode(request.password())));
		setupCodes.discard();
		limiter.clear(ip);
		log.info("Setup completed from {}", ip);
		return new AppUserPrincipal(user);
	}

	/**
	 * Checks the credentials (AUTH-3).
	 * @throws BadCredentialsException if they are wrong, without saying which part
	 */
	public AppUserPrincipal logIn(LoginRequest request, String ip) {
		limiter.acquire(ip);
		try {
			AppUserPrincipal principal = (AppUserPrincipal) authenticationManager
				.authenticate(
						UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password()))
				.getPrincipal();
			limiter.clear(ip);
			log.info("Signed in from {}", ip);
			return principal;
		}
		catch (BadCredentialsException ex) {
			log.warn("Failed sign-in from {}", ip);
			throw ex;
		}
	}

	/** Changes the password of the signed-in user (AUTH-9). This ends every other session. */
	@Transactional
	public AppUserPrincipal changePassword(String username, ChangePasswordRequest request, String ip) {
		limiter.acquire(ip);
		AppUser user = users.findByUsername(username).orElseThrow();
		if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
			log.warn("Wrong current password from {}", ip);
			throw new InvalidFieldException("currentPassword", "is incorrect");
		}
		limiter.clear(ip);
		user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
		log.info("Password changed from {}", ip);
		return new AppUserPrincipal(user);
	}

	/**
	 * Sets a new password without the current one, for the server administrator (AUTH-10).
	 * @return the username, or empty if setup isn't complete
	 */
	@Transactional
	public Optional<String> resetPassword(String newPassword) {
		return users.findFirstByOrderById().map(user -> {
			user.setPasswordHash(passwordEncoder.encode(newPassword));
			return user.getUsername();
		});
	}

}
