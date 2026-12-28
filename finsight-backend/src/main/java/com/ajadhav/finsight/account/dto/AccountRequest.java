package com.ajadhav.finsight.account.dto;

import com.ajadhav.finsight.account.enums.AccountType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The details of a new or edited account.
 *
 * @param openingBalance in paise; may be negative. The limit keeps sums exact in the browser and the database.
 */
public record AccountRequest(@NotBlank @Size(max = 100) String name, @NotNull AccountType type,
		@NotNull @Min(value = -MAX_BALANCE, message = BALANCE_MESSAGE) @Max(value = MAX_BALANCE,
				message = BALANCE_MESSAGE) Long openingBalance) {

	/** ₹1 lakh crore in paise. */
	private static final long MAX_BALANCE = 100_000_000_000_000L;

	private static final String BALANCE_MESSAGE = "must be at most ₹1 lakh crore, positive or negative";

	/** Phone keyboards often add a space after a completed word. */
	public AccountRequest {
		name = name == null ? null : name.strip();
	}

}
