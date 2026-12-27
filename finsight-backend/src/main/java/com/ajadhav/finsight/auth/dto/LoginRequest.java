package com.ajadhav.finsight.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(@NotBlank String username, @NotBlank String password, Boolean rememberMe) {

	/** Phone keyboards often add a space after a completed word. {@code rememberMe} is optional. */
	public LoginRequest {
		username = username == null ? null : username.strip();
		rememberMe = rememberMe != null && rememberMe;
	}

	/** Leaves out the password so that it can't reach the logs. */
	@Override
	public String toString() {
		return "LoginRequest[]";
	}

}
