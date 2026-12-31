package com.ajadhav.finsight.transaction.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ajadhav.finsight.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class TransactionControllerTests extends IntegrationTest {

	private static final String URL = "/api/v1/transactions";

	private static final long UNKNOWN = 999_999;

	private static final long MAX_AMOUNT = 100_000_000_000_000L;

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	private long bank;

	private long cash;

	private long archived;

	private long groceries;

	private long salary;

	@BeforeEach
	void setUp() {
		bank = insertAccount("SBI", 0);
		cash = insertAccount("Cash", 0);
		archived = insertAccount("Old", 1);
		groceries = categoryId("Groceries");
		salary = categoryId("Salary");
	}

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE FROM txn");
		jdbc.update("DELETE FROM account");
	}

	@Test
	void everyRequestNeedsASession() throws Exception {
		mvc.perform(get(URL)).andExpect(status().isUnauthorized());
		mvc.perform(get(URL + "/1")).andExpect(status().isUnauthorized());
		mvc.perform(get(URL + "/export")).andExpect(status().isUnauthorized());
		mvc.perform(delete(URL + "/1").with(csrf())).andExpect(status().isUnauthorized());
	}

	@Test
	void createsAnExpense() throws Exception {
		create(body("EXPENSE", "2026-12-28", 125_050, bank, null, groceries, " Big Bazaar ", "  ")).andExpect(
				status().isCreated())
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.type").value("EXPENSE"))
			.andExpect(jsonPath("$.date").value("2026-12-28"))
			.andExpect(jsonPath("$.amount").value(125_050))
			.andExpect(jsonPath("$.account.id").value(bank))
			.andExpect(jsonPath("$.account.name").value("SBI"))
			.andExpect(jsonPath("$.toAccount").value(nullValue()))
			.andExpect(jsonPath("$.category.name").value("Groceries"))
			.andExpect(jsonPath("$.description").value("Big Bazaar"))
			.andExpect(jsonPath("$.note").value(nullValue()))
			.andExpect(jsonPath("$.imported").value(false));
		Map<String, Object> row = jdbc.queryForMap("SELECT txn_date, note, created_at FROM txn");
		assertThat(row).containsEntry("txn_date", "2026-12-28").containsEntry("note", null);
		assertThat((String) row.get("created_at")).endsWith("Z");
	}

	@Test
	void createsATransferWithADescription() throws Exception {
		create(body("TRANSFER", "2026-12-28", 500, bank, cash, null, "ATM", "For the trip")).andExpect(
				status().isCreated())
			.andExpect(jsonPath("$.account.name").value("SBI"))
			.andExpect(jsonPath("$.toAccount.name").value("Cash"))
			.andExpect(jsonPath("$.category").value(nullValue()))
			.andExpect(jsonPath("$.description").value("ATM"))
			.andExpect(jsonPath("$.note").value("For the trip"));
	}

	@Test
	void accountBalancesFollowEveryChange() throws Exception {
		create(body("INCOME", "2026-12-01", 10_000, bank, null, salary, null, null)).andExpect(status().isCreated());
		create(body("EXPENSE", "2099-12-31", 3_000, bank, null, groceries, null, null))
			.andExpect(status().isCreated());
		assertBalances(0, 7_000);
		long id = jdbc.queryForObject("SELECT id FROM txn WHERE type = 'EXPENSE'", Long.class);
		update(id, body("TRANSFER", "2026-12-02", 4_000, bank, cash, null, null, null)).andExpect(status().isOk());
		assertBalances(4_000, 6_000);
		remove(id).andExpect(status().isNoContent());
		assertBalances(0, 10_000);
	}

	@Test
	void categoriesMustFitTheType() throws Exception {
		assertRefused(body("INCOME", "2026-12-28", 1, bank, null, groceries, null, null), "categoryId");
		assertRefused(body("EXPENSE", "2026-12-28", 1, bank, null, salary, null, null), "categoryId");
		assertRefused(body("EXPENSE", "2026-12-28", 1, bank, null, null, null, null), "categoryId");
		assertRefused(body("EXPENSE", "2026-12-28", 1, bank, null, UNKNOWN, null, null), "categoryId");
		assertRefused(body("TRANSFER", "2026-12-28", 1, bank, cash, groceries, null, null), "categoryId");
	}

	@Test
	void accountsMustFitTheType() throws Exception {
		assertRefused(body("EXPENSE", "2026-12-28", 1, null, null, groceries, null, null), "accountId");
		assertRefused(body("EXPENSE", "2026-12-28", 1, UNKNOWN, null, groceries, null, null), "accountId");
		assertRefused(body("EXPENSE", "2026-12-28", 1, bank, cash, groceries, null, null), "toAccountId");
		assertRefused(body("TRANSFER", "2026-12-28", 1, bank, null, null, null, null), "toAccountId");
		assertRefused(body("TRANSFER", "2026-12-28", 1, bank, bank, null, null, null), "toAccountId");
		assertRefused(body("TRANSFER", "2026-12-28", 1, bank, UNKNOWN, null, null, null), "toAccountId");
	}

	@Test
	void newTransactionsCannotUseArchivedAccounts() throws Exception {
		assertRefused(body("EXPENSE", "2026-12-28", 1, archived, null, groceries, null, null), "accountId");
		assertRefused(body("TRANSFER", "2026-12-28", 1, bank, archived, null, null, null), "toAccountId");
	}

	@Test
	void editingCanKeepAnArchivedAccountButNotChooseOne() throws Exception {
		long old = insert("EXPENSE", "2026-12-01", archived, null, groceries, null, null);
		update(old, body("EXPENSE", "2026-12-02", 5, archived, null, groceries, null, null))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.amount").value(5));
		update(old, body("TRANSFER", "2026-12-02", 5, bank, archived, null, null, null)).andExpect(status().isOk());

		long other = insert("EXPENSE", "2026-12-01", bank, null, groceries, null, null);
		assertFieldError(update(other, body("EXPENSE", "2026-12-01", 5, archived, null, groceries, null, null)),
				"accountId");
		assertThat(jdbc.queryForObject("SELECT account_id FROM txn WHERE id = ?", Long.class, other)).isEqualTo(bank);
	}

	@ParameterizedTest
	@CsvSource({ "0", "-1", "100000000000001" })
	void amountsMustBeInRange(long amount) throws Exception {
		assertRefused(body("EXPENSE", "2026-12-28", amount, bank, null, groceries, null, null), "amount");
	}

	@Test
	void acceptsTheLargestValues() throws Exception {
		create(body("EXPENSE", "2026-12-28", MAX_AMOUNT, bank, null, groceries, "x".repeat(500), "y".repeat(2000)))
			.andExpect(status().isCreated());
		assertRefused(body("EXPENSE", "2026-12-28", 1, bank, null, groceries, "x".repeat(501), null), "description");
		assertRefused(body("EXPENSE", "2026-12-28", 1, bank, null, groceries, null, "y".repeat(2001)), "note");
	}

	@Test
	void amountsMustBeWholePaise() throws Exception {
		String body = body("EXPENSE", "2026-12-28", 1, bank, null, groceries, null, null)
			.replace("\"amount\": 1", "\"amount\": 1.5");
		create(body).andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
	}

	@Test
	void datesMustExistAndBeInRange() throws Exception {
		create(body("EXPENSE", "2026-02-30", 1, bank, null, groceries, null, null)).andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
		for (String date : new String[] { "1899-12-31", "2100-01-01", "+12026-12-28" }) {
			assertRefused(body("EXPENSE", date, 1, bank, null, groceries, null, null), "date");
		}
		create(body("EXPENSE", "1900-01-01", 1, bank, null, groceries, null, null)).andExpect(status().isCreated());
		create(body("EXPENSE", "2099-12-31", 1, bank, null, groceries, null, null)).andExpect(status().isCreated());
	}

	@Test
	void anImportedExpenseCanBecomeATransfer() throws Exception {
		long id = insert("EXPENSE", "2026-12-01", bank, null, groceries, "ATM WDL 1234", null);
		jdbc.update("UPDATE txn SET imported = 1");
		update(id, body("TRANSFER", "2026-12-01", 100, bank, cash, null, "ATM WDL 1234", null))
			.andExpect(status().isOk());
		request(get(URL + "/" + id)).andExpect(status().isOk())
			.andExpect(jsonPath("$.type").value("TRANSFER"))
			.andExpect(jsonPath("$.toAccount.name").value("Cash"))
			.andExpect(jsonPath("$.category").value(nullValue()))
			.andExpect(jsonPath("$.description").value("ATM WDL 1234"))
			.andExpect(jsonPath("$.imported").value(true));
	}

	@Test
	void anUnknownTransactionIsNotFound() throws Exception {
		String url = URL + "/" + UNKNOWN;
		request(get(url)).andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
		update(UNKNOWN, body("EXPENSE", "2026-12-28", 1, bank, null, groceries, null, null))
			.andExpect(status().isNotFound());
		remove(UNKNOWN).andExpect(status().isNotFound());
	}

	@Test
	void theListIsNewestFirstAndPaginated() throws Exception {
		insert("EXPENSE", "2026-12-02", bank, null, groceries, "second", null);
		insert("EXPENSE", "2026-12-03", bank, null, groceries, "first", null);
		insert("EXPENSE", "2026-12-01", bank, null, groceries, "fourth", null);
		insert("EXPENSE", "2026-12-01", bank, null, groceries, "third", null);

		assertList("", "first", "second", "third", "fourth");
		assertList("?size=3", "first", "second", "third");
		request(get(URL + "?size=3&page=1")).andExpect(jsonPath("$.items[*].description").value(contains("fourth")))
			.andExpect(jsonPath("$.page").value(1))
			.andExpect(jsonPath("$.size").value(3))
			.andExpect(jsonPath("$.totalItems").value(4));
		request(get(URL + "?size=3&page=2")).andExpect(jsonPath("$.items.length()").value(0))
			.andExpect(jsonPath("$.totalItems").value(4));
		request(get(URL)).andExpect(jsonPath("$.size").value(50));
	}

	@Test
	void filtersWorkAloneAndTogether() throws Exception {
		insert("INCOME", "2026-12-04", bank, null, salary, "pay", null);
		insert("EXPENSE", "2026-12-03", cash, null, groceries, "veg", "from the Market");
		insert("TRANSFER", "2026-12-02", bank, cash, null, "atm", null);
		insert("EXPENSE", "2026-12-01", bank, null, groceries, "rice", null);

		assertList("?from=2026-12-02&to=2026-12-03", "veg", "atm");
		assertList("?accountId=" + cash, "veg", "atm");
		assertList("?categoryId=" + groceries, "veg", "rice");
		assertList("?type=TRANSFER", "atm");
		assertList("?q=RIC", "rice");
		assertList("?q=market", "veg");
		assertList("?q=&accountId=&type=&from=", "pay", "veg", "atm", "rice");
		assertList("?type=EXPENSE&from=2026-12-02&accountId=" + cash + "&categoryId=" + groceries + "&q=veg", "veg");
		request(get(URL + "?q=nothing")).andExpect(jsonPath("$.totalItems").value(0));
	}

	@Test
	void searchTakesWildcardsLiterally() throws Exception {
		insert("EXPENSE", "2026-12-04", bank, null, groceries, "50% off", null);
		insert("EXPENSE", "2026-12-03", bank, null, groceries, "a_b", null);
		insert("EXPENSE", "2026-12-02", bank, null, groceries, "c\\d", null);
		insert("EXPENSE", "2026-12-01", bank, null, groceries, "plain", null);
		for (String[] search : new String[][] { { "%", "50% off" }, { "_", "a_b" }, { "\\", "c\\d" } }) {
			request(get(URL).param("q", search[0]))
				.andExpect(jsonPath("$.items[*].description").value(contains(search[1])));
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "from=abc", "to=2026-02-30", "accountId=x", "type=GIFT", "page=-1", "page=10000001",
			"size=0", "size=101" })
	void refusesInvalidListParameters(String query) throws Exception {
		assertFieldError(request(get(URL + "?" + query)), query.substring(0, query.indexOf('=')));
	}

	@Test
	void exportsAsAFile() throws Exception {
		jdbc.update("UPDATE txn SET imported = 1, upi_transaction_id = '012345678901', amount = 125050 WHERE id = ?",
				insert("EXPENSE", "2026-12-26", bank, null, groceries, "किराना", "a note"));
		request(get(URL + "/export")).andExpect(status().isOk())
			.andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
			.andExpect(header().string("Content-Disposition", "attachment; filename=\"finsight-transactions.csv\""));
		assertThat(export("")).startsWith("\uFEFFDate,Type,")
			.endsWith("\r\n2026-12-26,Expense,1250.50,SBI,,Groceries,किराना,a note,012345678901,Yes\r\n");
	}

	@Test
	void exportsEveryMatchAndNotJustOnePage() throws Exception {
		for (int i = 0; i < 60; i++) {
			insert("EXPENSE", "2026-12-01", bank, null, groceries, "rice", null);
		}
		insert("TRANSFER", "2026-12-03", bank, cash, null, "atm", null);
		insert("INCOME", "2026-12-02", archived, null, salary, "pay", null);

		assertThat(export("")).hasLineCount(63).containsSubsequence("atm", "pay", "rice");
		assertThat(export("?size=1&page=1")).hasLineCount(63);
		assertThat(export("?type=EXPENSE")).hasLineCount(61).doesNotContain("atm", "pay");
		assertThat(export("?accountId=" + cash + "&from=2026-12-02&q=AT")).hasLineCount(2)
			.contains("2026-12-03,Transfer,1.00,SBI,Cash,,atm,,,No");
		assertThat(export("?q=nothing")).hasLineCount(1);
	}

	@Test
	void refusesToExportWithAnInvalidFilter() throws Exception {
		assertFieldError(request(get(URL + "/export?from=abc").accept("text/csv", "application/problem+json")), "from");
	}

	private String export(String query) throws Exception {
		return request(get(URL + "/export" + query)).andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
	}

	private void assertList(String query, String... descriptions) throws Exception {
		request(get(URL + query)).andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].description").value(contains(descriptions)));
	}

	/** In the order of the accounts list. */
	private void assertBalances(int cashBalance, int bankBalance) throws Exception {
		request(get("/api/v1/accounts"))
			.andExpect(jsonPath("$[*].balance").value(contains(cashBalance, bankBalance, 0)));
	}

	private void assertRefused(String body, String field) throws Exception {
		int before = countTransactions();
		assertFieldError(create(body), field);
		assertThat(countTransactions()).isEqualTo(before);
	}

	private static void assertFieldError(ResultActions result, String field) throws Exception {
		result.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.errors.length()").value(1))
			.andExpect(jsonPath("$.errors[0].field").value(field));
	}

	private ResultActions create(String body) throws Exception {
		return request(post(URL).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private ResultActions update(long id, String body) throws Exception {
		return request(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private ResultActions remove(long id) throws Exception {
		return request(delete(URL + "/" + id));
	}

	private ResultActions request(MockHttpServletRequestBuilder request) throws Exception {
		return mvc.perform(request.with(user("asha")).with(csrf()));
	}

	private static String body(String type, String date, long amount, Long accountId, Long toAccountId,
			Long categoryId, String description, String note) {
		return """
				{"type": "%s", "date": "%s", "amount": %d, "accountId": %d, "toAccountId": %d, "categoryId": %d,
				 "description": %s, "note": %s}""".formatted(type, date, amount, accountId, toAccountId, categoryId,
				quote(description), quote(note));
	}

	private static String quote(String text) {
		return text == null ? "null" : '"' + text + '"';
	}

	private long insertAccount(String name, int isArchived) {
		return jdbc.queryForObject("INSERT INTO account (name, type, archived) VALUES (?, 'BANK', ?) RETURNING id",
				Long.class, name, isArchived);
	}

	private long insert(String type, String date, long accountId, Long toAccountId, Long categoryId,
			String description, String note) {
		return jdbc.queryForObject("""
				INSERT INTO txn (type, txn_date, amount, account_id, to_account_id, category_id, description, note)
				VALUES (?, ?, 100, ?, ?, ?, ?, ?) RETURNING id""", Long.class, type, date, accountId, toAccountId,
				categoryId, description, note);
	}

	private long categoryId(String name) {
		return jdbc.queryForObject("SELECT id FROM category WHERE name = ?", Long.class, name);
	}

	private int countTransactions() {
		return jdbc.queryForObject("SELECT count(*) FROM txn", Integer.class);
	}

}
