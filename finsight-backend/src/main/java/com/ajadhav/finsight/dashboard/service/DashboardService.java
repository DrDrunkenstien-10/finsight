package com.ajadhav.finsight.dashboard.service;

import com.ajadhav.finsight.account.dto.AccountResponse;
import com.ajadhav.finsight.account.service.AccountService;
import com.ajadhav.finsight.common.exception.InvalidFieldException;
import com.ajadhav.finsight.dashboard.dto.DashboardPeriod;
import com.ajadhav.finsight.dashboard.dto.DashboardSummary;
import com.ajadhav.finsight.dashboard.dto.DashboardSummary.CategorySpending;
import com.ajadhav.finsight.dashboard.dto.MonthlyTotals;
import com.ajadhav.finsight.transaction.dto.CategoryTotal;
import com.ajadhav.finsight.transaction.enums.TransactionType;
import com.ajadhav.finsight.transaction.repository.TransactionRepository.MonthTotal;
import com.ajadhav.finsight.transaction.service.TransactionService;
import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Calculates the figures of the dashboard from the accounts and transactions. */
@Service
public class DashboardService {

	private static final int MONTHS = 12;

	private final AccountService accounts;

	private final TransactionService transactions;

	private final Clock clock;

	public DashboardService(AccountService accounts, TransactionService transactions, Clock clock,
			@Value("${finsight.time-zone}") ZoneId zone) {
		this.accounts = accounts;
		this.transactions = transactions;
		this.clock = clock.withZone(zone);
	}

	/** Summarises a period (DASH-3 to DASH-5). Archived accounts count towards the net worth (ACC-5). */
	@Transactional(readOnly = true)
	public DashboardSummary summary(DashboardPeriod period) {
		if (period.from().isAfter(period.to())) {
			throw new InvalidFieldException("to", "must not be before the start date");
		}
		long netWorth = accounts.list().stream().mapToLong(AccountResponse::balance).sum();
		List<CategoryTotal> totals = transactions.sumByCategory(period.from(), period.to());
		long income = sum(totals, TransactionType.INCOME);
		long expenses = sum(totals, TransactionType.EXPENSE);
		List<CategorySpending> spending = totals.stream()
			.filter(total -> total.type() == TransactionType.EXPENSE)
			.map(total -> new CategorySpending(total.categoryId(), total.name(), total.amount()))
			.toList();
		return new DashboardSummary(netWorth, income, expenses, savingsRate(income, expenses), spending);
	}

	/** The last 12 months including the current one, oldest first (DASH-6). Months without transactions are zero. */
	@Transactional(readOnly = true)
	public List<MonthlyTotals> monthlyTotals() {
		YearMonth current = YearMonth.now(clock);
		YearMonth first = current.minusMonths(MONTHS - 1);
		Map<String, MonthTotal> totals = transactions.sumByMonth(first.atDay(1), current.atEndOfMonth())
			.stream()
			.collect(Collectors.toMap(MonthTotal::getMonth, Function.identity()));
		return IntStream.range(0, MONTHS)
			.mapToObj(offset -> first.plusMonths(offset).toString())
			.map(month -> toMonthlyTotals(month, totals.get(month)))
			.toList();
	}

	private static MonthlyTotals toMonthlyTotals(String month, MonthTotal total) {
		return total == null ? new MonthlyTotals(month, 0, 0)
				: new MonthlyTotals(month, total.getIncome(), total.getExpenses());
	}

	private static long sum(List<CategoryTotal> totals, TransactionType type) {
		return totals.stream().filter(total -> total.type() == type).mapToLong(CategoryTotal::amount).sum();
	}

	private static Double savingsRate(long income, long expenses) {
		return income == 0 ? null : Math.round(1000.0 * (income - expenses) / income) / 10.0;
	}

}
