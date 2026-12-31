package com.ajadhav.finsight.backup.dto;

import com.ajadhav.finsight.account.enums.AccountType;
import com.ajadhav.finsight.category.enums.CategoryKind;
import com.ajadhav.finsight.transaction.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * All the user's data, without the login (DATA-1). This is a file format, described in SCHEMA.md §10: files made by
 * older versions must stay readable (DATA-5).
 *
 * @param formatVersion raised by every change that an older version of the app would misread
 */
public record Backup(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Integer formatVersion,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Instant createdAt,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull List<@NotNull @Valid BackupAccount> accounts,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull List<@NotNull @Valid BackupCategory> categories,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull List<@NotNull @Valid BackupTransaction> transactions,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull List<@NotNull @Valid BackupAccountMatch> gpayAccountMatches) {

	/** The version that this app writes, and the newest one that it reads. */
	public static final int FORMAT_VERSION = 1;

	/** ₹1 lakh crore in paise, as for data entered by hand. */
	private static final long MAX_AMOUNT = 100_000_000_000_000L;

	/** An account. Its balance is left out, because it is calculated. */
	public record BackupAccount(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long id,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 100) String name,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull AccountType type,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(-MAX_AMOUNT) @Max(MAX_AMOUNT) Long openingBalance,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean archived,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Instant createdAt,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Instant updatedAt) {
	}

	/** @param system whether this is the Uncategorised category of its kind */
	public record BackupCategory(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long id,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 100) String name,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull CategoryKind kind,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean system,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Instant createdAt,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Instant updatedAt) {
	}

	/** @param amount in paise */
	public record BackupTransaction(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long id,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull TransactionType type,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull LocalDate date,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Positive @Max(MAX_AMOUNT) Long amount,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long accountId,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = { "integer", "null" }) Long toAccountId,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = { "integer", "null" }) Long categoryId,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
					types = { "string", "null" }) @Size(max = 500) String description,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
					types = { "string", "null" }) @Size(max = 2000) String note,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean imported,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = { "string",
					"null" }) @Pattern(regexp = "[0-9]{12}", message = "must be 12 digits") String upiTransactionId,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Instant createdAt,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Instant updatedAt) {
	}

	/** Which account a bank account in Google Pay statements belongs to (GPAY-3). */
	public record BackupAccountMatch(
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 200) String bankAccount,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long accountId,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Instant createdAt,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Instant updatedAt) {
	}

}
