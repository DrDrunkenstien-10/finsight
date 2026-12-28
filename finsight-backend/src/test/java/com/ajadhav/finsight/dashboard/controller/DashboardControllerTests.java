package com.ajadhav.finsight.dashboard.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ajadhav.finsight.IntegrationTest;
import java.time.YearMonth;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

class DashboardControllerTests extends IntegrationTest {

	private static final String SUMMARY = "/api/v1/dashboard/summary";

	private static final String MONTHLY_TOTALS = "/api/v1/dashboard/monthly-totals";

	private static final String DECEMBER = SUMMARY + "?from=2026-12-01&to=2026-12-31";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Value("${finsight.time-zone}")
	private ZoneId zone;

	private long bank;

	private long archived;

	@BeforeEach
	void setUp() {
		bank = insertAccount("SBI", 100_000, 0);
		archived = insertAccount("Old", 5_000, 1);
	}

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE FROM txn");
		jdbc.update("DELETE FROM account");
	}

	@Test
	void everyRequestNeedsASession() throws Exception {
		mvc.perform(get(DECEMBER)).andExpect(status().isUnauthorized());
		mvc.perform(get(MONTHLY_TOTALS)).andExpect(status().isUnauthorized());
	}

	@Test
	void summarisesAPeriodWithoutTransfers() throws Exception {
		insert("INCOME", "2026-12-05", 10_000, "Salary");
		insert("EXPENSE", "2026-12-06", 1_000, "Fuel");
		insert("EXPENSE", "2026-12-07", 1_500, "Groceries");
		insert("EXPENSE", "2026-12-08", 500, "Groceries");
		insertTransfer("2026-12-09", 700);
		request(DECEMBER).andExpect(status().isOk())
			.andExpect(jsonPath("$.netWorth").value(112_000))
			.andExpect(jsonPath("$.income").value(10_000))
			.andExpect(jsonPath("$.expenses").value(3_000))
			.andExpect(jsonPath("$.savingsRate").value(70.0))
			.andExpect(jsonPath("$.spendingByCategory[*].name").value(contains("Groceries", "Fuel")))
			.andExpect(jsonPath("$.spendingByCategory[*].amount").value(contains(2_000, 1_000)))
			.andExpect(jsonPath("$.spendingByCategory[1].categoryId").value(categoryId("Fuel")));
	}

	@Test
	void includesBothEndsOfThePeriodAndTheNetWorthOfAllTime() throws Exception {
		insert("EXPENSE", "2026-11-30", 1, "Fuel");
		insert("EXPENSE", "2026-12-01", 10, "Fuel");
		insert("EXPENSE", "2026-12-31", 100, "Fuel");
		insert("EXPENSE", "2027-01-01", 1_000, "Fuel");
		request(DECEMBER).andExpect(jsonPath("$.expenses").value(110))
			.andExpect(jsonPath("$.netWorth").value(105_000 - 1_111));
		request(SUMMARY + "?from=2026-12-01&to=2026-12-01").andExpect(jsonPath("$.expenses").value(10));
	}

	@Test
	void hasNoSavingsRateWithoutIncome() throws Exception {
		insert("EXPENSE", "2026-12-05", 100, "Fuel");
		request(DECEMBER).andExpect(jsonPath("$.savingsRate").value(nullValue()));
	}

	@Test
	void worksWithoutAnyData() throws Exception {
		cleanUp();
		request(DECEMBER).andExpect(status().isOk())
			.andExpect(jsonPath("$.netWorth").value(0))
			.andExpect(jsonPath("$.income").value(0))
			.andExpect(jsonPath("$.spendingByCategory.length()").value(0));
		request(MONTHLY_TOTALS).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(12));
	}

	@ParameterizedTest
	@CsvSource({ "to=2026-12-31, from", "from=2026-12-01, to", "from=2026-13-01&to=2026-12-31, from",
			"from=2026-12-02&to=2026-12-01, to" })
	void periodsMustBeValid(String query, String field) throws Exception {
		request(SUMMARY + "?" + query).andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.errors.length()").value(1))
			.andExpect(jsonPath("$.errors[0].field").value(field));
	}

	@Test
	void totalsTheLastTwelveMonths() throws Exception {
		YearMonth current = YearMonth.now(zone);
		insert("INCOME", current.atDay(1).toString(), 900, "Salary");
		insert("EXPENSE", current.atEndOfMonth().toString(), 400, "Fuel");
		insertTransfer(current.atDay(1).toString(), 50);
		insert("EXPENSE", current.minusMonths(11).atDay(1).toString(), 30, "Fuel");
		insert("EXPENSE", current.minusMonths(12).atEndOfMonth().toString(), 7, "Fuel");
		request(MONTHLY_TOTALS).andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(12))
			.andExpect(jsonPath("$[0].month").value(current.minusMonths(11).toString()))
			.andExpect(jsonPath("$[0].expenses").value(30))
			.andExpect(jsonPath("$[1].expenses").value(0))
			.andExpect(jsonPath("$[11].month").value(current.toString()))
			.andExpect(jsonPath("$[11].income").value(900))
			.andExpect(jsonPath("$[11].expenses").value(400));
	}

	/** The first row is small on purpose: in a native query, the driver would take the column's type from it. */
	@Test
	void monthlyTotalsAreNotLimitedToAnInt() throws Exception {
		long large = 100_000_000_000_000L;
		YearMonth current = YearMonth.now(zone);
		insert("INCOME", current.minusMonths(1).atDay(1).toString(), 1, "Salary");
		insert("INCOME", current.atDay(1).toString(), large, "Salary");
		insert("EXPENSE", current.atDay(1).toString(), large - 1, "Fuel");
		request(MONTHLY_TOTALS).andExpect(jsonPath("$[10].income").value(1))
			.andExpect(jsonPath("$[11].income").value(large))
			.andExpect(jsonPath("$[11].expenses").value(large - 1));
	}

	private ResultActions request(String url) throws Exception {
		return mvc.perform(get(url).with(user("asha")));
	}

	private long insertAccount(String name, long openingBalance, int isArchived) {
		return jdbc.queryForObject(
				"INSERT INTO account (name, type, opening_balance, archived) VALUES (?, 'BANK', ?, ?) RETURNING id",
				Long.class, name, openingBalance, isArchived);
	}

	private void insert(String type, String date, long amount, String category) {
		jdbc.update("INSERT INTO txn (type, txn_date, amount, account_id, category_id) VALUES (?, ?, ?, ?, ?)", type,
				date, amount, bank, categoryId(category));
	}

	private void insertTransfer(String date, long amount) {
		jdbc.update("INSERT INTO txn (type, txn_date, amount, account_id, to_account_id) VALUES ('TRANSFER', ?, ?, ?, ?)",
				date, amount, bank, archived);
	}

	private long categoryId(String name) {
		return jdbc.queryForObject("SELECT id FROM category WHERE name = ?", Long.class, name);
	}

}
