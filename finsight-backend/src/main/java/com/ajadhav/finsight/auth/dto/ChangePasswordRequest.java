package com.ajadhav.finsight.auth.dto;

import com.ajadhav.finsight.auth.validator.ValidPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ChangePasswordRequest(@NotBlank String currentPassword, @NotNull @ValidPassword String newPassword) {

	/** Leaves out the passwords so that they can't reach the logs. */
	@Override
	public String toString() {
		return "ChangePasswordRequest[]";
	}

}
