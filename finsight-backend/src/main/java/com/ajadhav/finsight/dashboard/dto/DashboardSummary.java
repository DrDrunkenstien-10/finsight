package com.ajadhav.finsight.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * The figures of the dashboard for a period. Money is in paise.
 *
 * @param netWorth the current balance of all accounts, whatever the period
 * @param income without transfers
 * @param expenses without transfers
 * @param savingsRate the percentage of the income that wasn't spent, with one decimal place. Negative if more was spent
 * than earned, and null without income (DASH-4).
 * @param spendingByCategory largest first, without categories that have no spending
 */
public record DashboardSummary(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long netWorth,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long income,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long expenses,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = { "number", "null" }) Double savingsRate,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<CategorySpending> spendingByCategory) {

	/** What was spent on one category. */
	public record CategorySpending(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long categoryId,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long amount) {
	}

}
