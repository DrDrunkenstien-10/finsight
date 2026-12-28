package com.ajadhav.finsight.gpay.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A row of the statement that can't be imported.
 *
 * @param text the row as it is in the statement, so that the user can enter it by hand
 */
public record UnreadableRow(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String text,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String reason) {
}
