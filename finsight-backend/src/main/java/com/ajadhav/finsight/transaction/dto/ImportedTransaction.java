package com.ajadhav.finsight.transaction.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * A payment from a statement.
 *
 * @param upiTransactionId 12 digits, different for every payment
 */
public record ImportedTransaction(@NotNull @Valid TransactionRequest details,
		@NotNull @Pattern(regexp = "[0-9]{12}", message = "must be 12 digits") String upiTransactionId) {
}
