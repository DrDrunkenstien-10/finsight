package com.ajadhav.finsight.auth.controller;

import com.ajadhav.finsight.auth.dto.AuthStatus;
import com.ajadhav.finsight.auth.dto.ChangePasswordRequest;
import com.ajadhav.finsight.auth.dto.LoginRequest;
import com.ajadhav.finsight.auth.dto.SetupRequest;
import com.ajadhav.finsight.auth.security.AppUserPrincipal;
import com.ajadhav.finsight.auth.service.AuthService;
import com.ajadhav.finsight.auth.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Setup, sign-in and password change. Sign-out is handled by the security
 * filter chain.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

	private final AuthService auth;

	private final SessionService sessions;

	public AuthController(AuthService auth, SessionService sessions) {
		this.auth = auth;
		this.sessions = sessions;
	}

	/** Public, and also gives the client its first CSRF cookie. */
	@GetMapping("/status")
	public AuthStatus status(@AuthenticationPrincipal AppUserPrincipal user) {
		return new AuthStatus(auth.isSetupRequired(), user == null ? null : user.username());
	}

	/** Creates the user and signs them in. */
	@PostMapping("/setup")
	@ResponseStatus(HttpStatus.CREATED)
	public AuthStatus setUp(@Valid @RequestBody SetupRequest body, HttpServletRequest request,
			HttpServletResponse response) {
		AppUserPrincipal user = auth.setUp(body, request.getRemoteAddr());
		sessions.start(user, false, request, response);
		return new AuthStatus(false, user.username());
	}

	/** Signs the user in. */
	@PostMapping("/login")
	public AuthStatus logIn(@Valid @RequestBody LoginRequest body, HttpServletRequest request,
			HttpServletResponse response) {
		AppUserPrincipal user = auth.logIn(body, request.getRemoteAddr());
		sessions.start(user, body.rememberMe(), request, response);
		return new AuthStatus(false, user.username());
	}

	/** Changes the password and signs out every other device. */
	@PutMapping("/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void changePassword(@AuthenticationPrincipal AppUserPrincipal user,
			@Valid @RequestBody ChangePasswordRequest body, HttpServletRequest request, HttpServletResponse response) {
		AppUserPrincipal updated = auth.changePassword(user.username(), body, request.getRemoteAddr());
		sessions.renew(updated, request, response);
	}
}
