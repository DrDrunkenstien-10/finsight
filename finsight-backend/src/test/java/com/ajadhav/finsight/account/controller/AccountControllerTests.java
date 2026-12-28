package com.ajadhav.finsight.account.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ajadhav.finsight.IntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class AccountControllerTests extends IntegrationTest {

	private static final long UNKNOWN = 999_999;

	private static final long MAX_BALANCE = 100_000_000_000_000L;

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE FROM txn");
		jdbc.update("DELETE FROM account");
	}

	@Test
	void balancesIncludeEveryKindOfTransaction() throws Exception {
		long bank = insertAccount("Bank", 100_000);
		long cash = insertAccount("Cash", -5_000);
		insertAccount("Unused", -700);
		insertTransaction("INCOME", 50_000, bank, null);
		insertTransaction("EXPENSE", 20_050, bank, null);
		insertTransaction("EXPENSE", 300, cash, null);
		insertTransaction("TRANSFER", 10_000, bank, cash);
		insertTransaction("TRANSFER", 1_000, cash, bank);

		request(get("/api/v1/accounts")).andExpect(status().isOk())
			.andExpect(jsonPath("$[*].name").value(contains("Bank", "Cash", "Unused")))
			.andExpect(jsonPath("$[*].openingBalance").value(contains(100_000, -5_000, -700)))
			.andExpect(jsonPath("$[*].balance").value(contains(120_950, 3_700, -700)))
			.andExpect(jsonPath("$[*].transactionCount").value(contains(4, 3, 0)));
	}

	/** The first account is small on purpose: in a native query, the driver would take the column's type from it. */
	@Test
	void balancesAreNotLimitedToAnInt() throws Exception {
		insertTransaction("INCOME", 1, insertAccount("Cash", 0), null);
		insertTransaction("INCOME", MAX_BALANCE, insertAccount("SBI", 0), null);
		request(get("/api/v1/accounts")).andExpect(jsonPath("$[0].balance").value(1))
			.andExpect(jsonPath("$[1].balance").value(MAX_BALANCE));
	}

	@Test
	void listIsSortedByNameWithArchivedAccountsLast() throws Exception {
		archive(insertAccount("Axis", 0));
		insertAccount("SBI", 0);
		insertAccount("cash", 0);
		request(get("/api/v1/accounts")).andExpect(jsonPath("$[*].name").value(contains("cash", "SBI", "Axis")))
			.andExpect(jsonPath("$[*].archived").value(contains(false, false, true)));
	}

	@Test
	void everyRequestNeedsASession() throws Exception {
		mvc.perform(get("/api/v1/accounts")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/v1/accounts/1/archive").with(csrf())).andExpect(status().isUnauthorized());
		mvc.perform(delete("/api/v1/accounts/1").with(csrf())).andExpect(status().isUnauthorized());
	}

	@Test
	void createReturnsTheAccount() throws Exception {
		create(" SBI ", "BANK", -12_550).andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.name").value("SBI"))
			.andExpect(jsonPath("$.type").value("BANK"))
			.andExpect(jsonPath("$.openingBalance").value(-12_550))
			.andExpect(jsonPath("$.balance").value(-12_550))
			.andExpect(jsonPath("$.archived").value(false))
			.andExpect(jsonPath("$.transactionCount").value(0));
		assertThat(jdbc.queryForObject("SELECT opening_balance FROM account WHERE name = 'SBI'", Long.class))
			.isEqualTo(-12_550);
	}

	@Test
	void createLimitsTheLengthOfTheName() throws Exception {
		create("x".repeat(100), "CASH", 0).andExpect(status().isCreated());
		assertFieldError(create("y".repeat(101), "CASH", 0), "name");
		assertFieldError(create("  ", "CASH", 0), "name");
	}

	@Test
	void createLimitsTheOpeningBalance() throws Exception {
		create("Most", "BANK", MAX_BALANCE).andExpect(status().isCreated());
		create("Least", "BANK", -MAX_BALANCE).andExpect(status().isCreated());
		assertFieldError(create("More", "BANK", MAX_BALANCE + 1), "openingBalance");
		assertFieldError(create("Less", "BANK", -MAX_BALANCE - 1), "openingBalance");
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"name\": \"SBI\", \"openingBalance\": 0}", "{\"name\": \"SBI\", \"type\": \"BANK\"}",
			"{\"name\": \"SBI\", \"type\": \"CREDIT_CARD\", \"openingBalance\": 0}",
			"{\"name\": \"SBI\", \"type\": \"SAVINGS\", \"openingBalance\": 0}",
			"{\"name\": \"SBI\", \"type\": \"BANK\", \"openingBalance\": 1250.5}" })
	void createNeedsAV1TypeAndWholePaise(String body) throws Exception {
		request(json(post("/api/v1/accounts"), body)).andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM account", Integer.class)).isZero();
	}

	@Test
	void namesAreUniqueIgnoringCaseEvenIfArchived() throws Exception {
		insertAccount("SBI", 0);
		archive(insertAccount("Axis", 0));
		assertFieldError(create("sbi", "CASH", 0), "name");
		assertFieldError(create("axis", "BANK", 0), "name");
	}

	@Test
	void updateChangesTheDetailsAndTheBalance() throws Exception {
		long id = insertAccount("SBI", 10_000);
		insertTransaction("EXPENSE", 2_500, id, null);
		update(id, " Wallet ", "CASH", 5_000).andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value("Wallet"))
			.andExpect(jsonPath("$.type").value("CASH"))
			.andExpect(jsonPath("$.openingBalance").value(5_000))
			.andExpect(jsonPath("$.balance").value(2_500))
			.andExpect(jsonPath("$.transactionCount").value(1));
		request(get("/api/v1/accounts")).andExpect(jsonPath("$[0].name").value("Wallet"))
			.andExpect(jsonPath("$[0].type").value("CASH"))
			.andExpect(jsonPath("$[0].balance").value(2_500));
	}

	@Test
	void updateCanChangeOnlyTheCaseOfTheName() throws Exception {
		update(insertAccount("sbi", 0), "SBI", "BANK", 0).andExpect(status().isOk());
		request(get("/api/v1/accounts")).andExpect(jsonPath("$[0].name").value("SBI"));
	}

	@Test
	void updateRefusesInvalidDetails() throws Exception {
		insertAccount("Cash", 0);
		long id = insertAccount("SBI", 0);
		assertFieldError(update(id, "cash", "BANK", 0), "name");
		assertFieldError(update(id, " ", "BANK", 0), "name");
		assertFieldError(update(id, "SBI", "BANK", MAX_BALANCE + 1), "openingBalance");
		request(get("/api/v1/accounts")).andExpect(jsonPath("$[*].name").value(contains("Cash", "SBI")));
	}

	@Test
	void archivingKeepsTheBalanceAndCanBeUndone() throws Exception {
		long id = insertAccount("SBI", 10_000);
		insertTransaction("INCOME", 500, id, null);
		for (int i = 0; i < 2; i++) {
			archive(id).andExpect(status().isOk())
				.andExpect(jsonPath("$.archived").value(true))
				.andExpect(jsonPath("$.balance").value(10_500));
		}
		request(get("/api/v1/accounts")).andExpect(jsonPath("$[0].archived").value(true));
		for (int i = 0; i < 2; i++) {
			restore(id).andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(false));
		}
		request(get("/api/v1/accounts")).andExpect(jsonPath("$[0].archived").value(false));
	}

	@Test
	void anUnusedAccountCanBeDeleted() throws Exception {
		long id = insertAccount("SBI", 10_000);
		remove(id).andExpect(status().isNoContent());
		assertThat(exists(id)).isFalse();
	}

	@Test
	void anAccountWithTransactionsCannotBeDeleted() throws Exception {
		long source = insertAccount("SBI", 0);
		long destination = insertAccount("Cash", 0);
		insertTransaction("TRANSFER", 500, source, destination);
		for (long id : new long[] { source, destination }) {
			remove(id).andExpect(status().isConflict())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
			assertThat(exists(id)).isTrue();
		}
	}

	@Test
	void anUnknownAccountIsNotFound() throws Exception {
		update(UNKNOWN, "SBI", "BANK", 0).andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
		archive(UNKNOWN).andExpect(status().isNotFound());
		restore(UNKNOWN).andExpect(status().isNotFound());
		remove(UNKNOWN).andExpect(status().isNotFound());
	}

	private ResultActions create(String name, String type, long openingBalance) throws Exception {
		return request(json(post("/api/v1/accounts"), body(name, type, openingBalance)));
	}

	private ResultActions update(long id, String name, String type, long openingBalance) throws Exception {
		return request(json(put("/api/v1/accounts/" + id), body(name, type, openingBalance)));
	}

	private ResultActions archive(long id) throws Exception {
		return request(post("/api/v1/accounts/" + id + "/archive"));
	}

	private ResultActions restore(long id) throws Exception {
		return request(post("/api/v1/accounts/" + id + "/restore"));
	}

	private ResultActions remove(long id) throws Exception {
		return request(delete("/api/v1/accounts/" + id));
	}

	private ResultActions request(MockHttpServletRequestBuilder request) throws Exception {
		return mvc.perform(request.with(user("asha")).with(csrf()));
	}

	private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
		return request.contentType(MediaType.APPLICATION_JSON).content(body);
	}

	private static String body(String name, String type, long openingBalance) {
		return """
				{"name": "%s", "type": "%s", "openingBalance": %d}""".formatted(name, type, openingBalance);
	}

	private static void assertFieldError(ResultActions result, String field) throws Exception {
		result.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.errors.length()").value(1))
			.andExpect(jsonPath("$.errors[0].field").value(field));
	}

	private long insertAccount(String name, long openingBalance) {
		return jdbc.queryForObject(
				"INSERT INTO account (name, type, opening_balance) VALUES (?, 'BANK', ?) RETURNING id", Long.class,
				name, openingBalance);
	}

	private void insertTransaction(String type, long amount, long accountId, Long toAccountId) {
		jdbc.update("""
				INSERT INTO txn (type, txn_date, amount, account_id, to_account_id, category_id)
				VALUES (?, '2026-12-28', ?, ?, ?, (SELECT id FROM category WHERE kind = ? AND is_system = 1))""", type,
				amount, accountId, toAccountId, type);
	}

	private boolean exists(long id) {
		return jdbc.queryForObject("SELECT count(*) FROM account WHERE id = ?", Integer.class, id) == 1;
	}

}
