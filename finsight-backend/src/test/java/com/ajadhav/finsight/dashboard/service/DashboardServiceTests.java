package com.ajadhav.finsight.dashboard.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ajadhav.finsight.account.service.AccountService;
import com.ajadhav.finsight.dashboard.dto.DashboardPeriod;
import com.ajadhav.finsight.dashboard.dto.MonthlyTotals;
import com.ajadhav.finsight.transaction.dto.CategoryTotal;
import com.ajadhav.finsight.transaction.enums.TransactionType;
import com.ajadhav.finsight.transaction.repository.TransactionRepository.MonthTotal;
import com.ajadhav.finsight.transaction.service.TransactionService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DashboardServiceTests {

	private static final DashboardPeriod DECEMBER = new DashboardPeriod(LocalDate.of(2026, 12, 1),
			LocalDate.of(2026, 12, 31));

	private final TransactionService transactions = mock(TransactionService.class);

	@ParameterizedTest
	@CsvSource({ "10000, 2500, 75.0", "10000, 10000, 0.0", "10000, 15000, -50.0", "10000, 0, 100.0",
			"30000, 10000, 66.7", "30000, 20000, 33.3", "1, 100000000000000, -9999999999999900.0", "0, 500,", "0, 0," })
	void savingsRateIsTheShareOfTheIncomeThatIsLeft(long income, long expenses, Double rate) {
		when(transactions.sumByCategory(any(), any()))
			.thenReturn(List.of(new CategoryTotal(1, "Rent", TransactionType.EXPENSE, expenses),
					new CategoryTotal(2, "Salary", TransactionType.INCOME, income)));
		assertThat(serviceAt("2026-12-28T10:00:00Z").summary(DECEMBER).savingsRate()).isEqualTo(rate);
	}

	@Test
	void monthsWithoutTransactionsAreZero() {
		MonthTotal october = monthTotal("2026-10", 500, 200);
		when(transactions.sumByMonth(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)))
			.thenReturn(List.of(october));
		List<MonthlyTotals> totals = serviceAt("2026-12-28T10:00:00Z").monthlyTotals();
		assertThat(totals).extracting(MonthlyTotals::month)
			.containsExactly("2026-01", "2026-02", "2026-03", "2026-04", "2026-05", "2026-06", "2026-07", "2026-08",
					"2026-09", "2026-10", "2026-11", "2026-12");
		assertThat(totals.get(9)).isEqualTo(new MonthlyTotals("2026-10", 500, 200));
		assertThat(totals.get(10)).isEqualTo(new MonthlyTotals("2026-11", 0, 0));
	}

	/** In India, a month starts at 18:30 UTC on the day before. */
	@ParameterizedTest
	@CsvSource({ "2026-12-31T18:29:59Z, 2026-12", "2026-12-31T18:30:00Z, 2027-01" })
	void theCurrentMonthFollowsTheConfiguredTimeZone(String now, String lastMonth) {
		assertThat(serviceAt(now).monthlyTotals()).last().extracting(MonthlyTotals::month).isEqualTo(lastMonth);
	}

	private DashboardService serviceAt(String now) {
		return new DashboardService(mock(AccountService.class), transactions,
				Clock.fixed(Instant.parse(now), ZoneOffset.UTC), ZoneId.of("Asia/Kolkata"));
	}

	private static MonthTotal monthTotal(String month, long income, long expenses) {
		MonthTotal total = mock(MonthTotal.class);
		when(total.getMonth()).thenReturn(month);
		when(total.getIncome()).thenReturn(income);
		when(total.getExpenses()).thenReturn(expenses);
		return total;
	}

}
