package com.ajadhav.finsight.auth.dto;

import com.ajadhav.finsight.auth.validator.ValidPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SetupRequest(@NotBlank String setupCode, @NotNull @Size(min = 3, max = 50) String username,
		@NotNull @ValidPassword String password) {

	/** Phone keyboards often add a space after a completed word. */
	public SetupRequest {
		username = username == null ? null : username.strip();
	}

	/** Leaves out the password so that it can't reach the logs. */
	@Override
	public String toString() {
		return "SetupRequest[]";
	}

}
