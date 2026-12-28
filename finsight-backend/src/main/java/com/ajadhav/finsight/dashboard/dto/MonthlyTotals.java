package com.ajadhav.finsight.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Income and expenses of one month in paise, without transfers.
 *
 * @param month as {@code YYYY-MM}
 */
public record MonthlyTotals(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String month,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long income,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long expenses) {
}
