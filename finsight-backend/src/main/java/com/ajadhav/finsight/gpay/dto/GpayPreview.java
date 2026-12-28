package com.ajadhav.finsight.gpay.dto;

import com.ajadhav.finsight.transaction.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/**
 * A statement for the user to review before importing it (GPAY-4).
 *
 * @param bankAccounts every bank account that the rows name
 */
public record GpayPreview(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<BankAccount> bankAccounts,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Row> rows,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<UnreadableRow> unreadable,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Total sent,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Total received) {

	/**
	 * A bank account named in the statement.
	 *
	 * @param accountId the account it was matched to last time, or null
	 */
	public record BankAccount(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = { "integer", "null" }) Long accountId) {
	}

	/**
	 * One payment.
	 *
	 * @param amount in paise
	 * @param toBankAccount the destination of a self transfer, or null if it isn't known
	 * @param possibleDuplicateAccountIds the accounts in which this payment may already have been entered by hand
	 */
	public record Row(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String upiTransactionId,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate date,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) TransactionType type,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String description,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long amount,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bankAccount,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = { "string", "null" }) String toBankAccount,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean alreadyImported,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Long> possibleDuplicateAccountIds) {
	}

	/**
	 * A total without self transfers, in paise (GPAY-13).
	 *
	 * @param stated as named in the statement, or null
	 * @param read the sum of the rows
	 */
	public record Total(
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = { "integer", "null" }) Long stated,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long read) {
	}

}
