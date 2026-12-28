package com.ajadhav.finsight.transaction.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * One page of the transaction list.
 *
 * @param page starts at 0
 * @param totalItems the number of matching transactions on all pages
 */
public record TransactionPage(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<TransactionResponse> items,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int page,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalItems) {
}
