package com.ajadhav.finsight.transaction.dto;

import com.ajadhav.finsight.transaction.enums.TransactionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * The details of a new or edited transaction.
 *
 * @param amount in paise
 * @param accountId the source account of a transfer, otherwise the only account
 * @param toAccountId the destination account; only for transfers
 * @param categoryId only for income and expenses, which need one
 */
public record TransactionRequest(@NotNull TransactionType type, @NotNull LocalDate date,
		@NotNull @Positive @Max(value = MAX_AMOUNT, message = "must be at most ₹1 lakh crore") Long amount,
		@NotNull Long accountId, Long toAccountId, Long categoryId, @Size(max = 500) String description,
		@Size(max = 2000) String note) {

	/** ₹1 lakh crore in paise. */
	private static final long MAX_AMOUNT = 100_000_000_000_000L;

	/** Stores an empty text as null, so that there is only one way to have none. */
	public TransactionRequest {
		description = stripToNull(description);
		note = stripToNull(note);
	}

	private static String stripToNull(String text) {
		return text == null || text.isBlank() ? null : text.strip();
	}

}
