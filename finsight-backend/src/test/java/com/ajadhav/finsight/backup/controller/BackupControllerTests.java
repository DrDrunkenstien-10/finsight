package com.ajadhav.finsight.backup.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ajadhav.finsight.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class BackupControllerTests extends IntegrationTest {

	private static final String URL = "/api/v1/backup";

	/** Above the int range, which the driver once cut off. */
	private static final long LARGE = 5_000_000_000L;

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private JsonMapper json;

	/** The default categories, which other test classes share. */
	private String defaults;

	private long groceries;

	private long salary;

	@BeforeEach
	void setUp() throws Exception {
		defaults = download();
		groceries = categoryId("Groceries");
		salary = categoryId("Salary");
		jdbc.update("""
				INSERT INTO account (id, name, type, opening_balance, archived, created_at, updated_at) VALUES
				    (11, 'Cash', 'CASH', -500, 0, '2026-01-02T03:04:05.006Z', '2026-02-03T04:05:06.000Z'),
				    (12, 'SBI', 'BANK', ?, 0, '2026-01-02T03:04:05.006Z', '2026-02-03T04:05:06.000Z'),
				    (13, 'Old', 'BANK', 0, 1, '2026-01-02T03:04:05.006Z', '2026-02-03T04:05:06.000Z')""", LARGE);
		jdbc.update("""
				INSERT INTO txn (id, type, txn_date, amount, account_id, to_account_id, category_id, description, note,
				                 imported, upi_transaction_id) VALUES
				    (21, 'EXPENSE', '2026-11-01', 100, 11, NULL, ?, 'किराना ₹', 'A note', 1, '100000000001'),
				    (22, 'INCOME', '2026-11-02', ?, 12, NULL, ?, NULL, NULL, 0, NULL),
				    (23, 'TRANSFER', '2026-11-03', 300, 13, 11, NULL, NULL, NULL, 0, NULL)""", groceries, LARGE, salary);
		jdbc.update("INSERT INTO gpay_account_match (bank_account, account_id) VALUES ('Test Bank 1234', 12)");
		jdbc.update("INSERT INTO category (name, kind) VALUES ('Pets', 'EXPENSE')");
	}

	@AfterEach
	void cleanUp() throws Exception {
		jdbc.update("DELETE FROM app_user");
		restore(defaults).andExpect(status().isNoContent());
	}

	@Test
	void everyRequestNeedsASession() throws Exception {
		mvc.perform(get(URL)).andExpect(status().isUnauthorized());
		mvc.perform(post(URL + "/restore").with(csrf())).andExpect(status().isUnauthorized());
		mvc.perform(post(URL + "/restore").with(user("asha"))).andExpect(status().isForbidden());
	}

	@Test
	void downloadsEverythingAsAFile() throws Exception {
		mvc.perform(get(URL).with(user("asha")))
			.andExpect(status().isOk())
			.andExpect(header().string("Content-Disposition",
					matchesPattern("attachment; filename=\"finsight-backup-\\d{4}-\\d\\d-\\d\\d\\.json\"")))
			.andExpect(header().string("Cache-Control", containsString("no-store")))
			.andExpect(jsonPath("$.formatVersion").value(1))
			.andExpect(jsonPath("$.accounts.length()").value(3))
			.andExpect(jsonPath("$.accounts[1].openingBalance").value(LARGE))
			.andExpect(jsonPath("$.accounts[2].archived").value(true))
			.andExpect(jsonPath("$.accounts[0].createdAt").value("2026-01-02T03:04:05.006Z"))
			.andExpect(jsonPath("$.categories.length()").value(29))
			.andExpect(jsonPath("$.transactions[0].date").value("2026-11-01"))
			.andExpect(jsonPath("$.transactions[0].upiTransactionId").value("100000000001"))
			.andExpect(jsonPath("$.transactions[1].amount").value(LARGE))
			.andExpect(jsonPath("$.transactions[2].toAccountId").value(11))
			.andExpect(jsonPath("$.gpayAccountMatches[0].bankAccount").value("Test Bank 1234"));
	}

	@Test
	void leavesOutTheLogin() throws Exception {
		insertUser();
		assertThat(download()).doesNotContain("someone").doesNotContain("secret-hash");
	}

	@Test
	void restoreBringsBackExactlyWhatWasThere() throws Exception {
		insertUser();
		String backup = download();
		jdbc.update("DELETE FROM txn WHERE id <> 22");
		jdbc.update("UPDATE txn SET amount = 1, note = 'changed'");
		jdbc.update("UPDATE account SET name = 'Renamed', archived = 1 WHERE id = 12");
		jdbc.update("UPDATE category SET name = 'Renamed' WHERE id = ?", groceries);
		jdbc.update("DELETE FROM gpay_account_match");
		jdbc.update("INSERT INTO account (name, type) VALUES ('New', 'CASH')");

		restore(backup).andExpect(status().isNoContent());
		assertThat(withoutDate(download())).isEqualTo(withoutDate(backup));
		assertThat(jdbc.queryForObject("SELECT password_hash FROM app_user", String.class)).isEqualTo("secret-hash");
	}

	/** On another install, the same categories may have other IDs. */
	@Test
	void restoresOntoAnInstallWithOtherIds() throws Exception {
		String backup = download();
		jdbc.update("DELETE FROM txn");
		jdbc.update("DELETE FROM account");
		jdbc.update("UPDATE category SET id = id + 1000");

		restore(backup).andExpect(status().isNoContent());
		assertThat(withoutDate(download())).isEqualTo(withoutDate(backup));
	}

	@Test
	void newEntriesCanBeAddedAfterARestore() throws Exception {
		restore(download()).andExpect(status().isNoContent());
		mvc.perform(post("/api/v1/transactions").with(user("asha"))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"type": "EXPENSE", "date": "2026-12-01", "amount": 5, "accountId": 11, "categoryId": %d}"""
				.formatted(groceries)))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").value(24));
	}

	@ParameterizedTest
	@ValueSource(strings = { "not json", "null", "[]", "{}", "{\"formatVersion\": 0}", "{\"formatVersion\": \"x\"}" })
	void refusesOtherFiles(String file) throws Exception {
		assertRefused(file, "isn't a Finsight backup");
	}

	@Test
	void refusesNewerFormatsEvenIfTheyAreUnreadable() throws Exception {
		assertRefused("{\"accounts\": {\"new\": true}, \"formatVersion\": 2}", "newer version");
	}

	@Test
	void refusesInvalidValues() throws Exception {
		assertRefused("{\"formatVersion\": 1}", "must not be null");
		assertRefused(edited(backup -> first(backup, "transactions").put("amount", 0)),
				"transactions[0].amount must be greater than 0");
		assertRefused(edited(backup -> first(backup, "transactions").put("amount", 1.5)), "can't be read");
		assertRefused(edited(backup -> first(backup, "transactions").put("date", "2026-02-30")), "can't be read");
		assertRefused(edited(backup -> first(backup, "accounts").put("type", "CREDIT_CARD")), "can't be read");
		assertRefused(edited(backup -> first(backup, "accounts").putNull("name")), "accounts[0].name");
		assertRefused(edited(backup -> array(backup, "accounts").addNull()), "must not be null");
	}

	@Test
	void refusesCategoriesThatBreakTheRules() throws Exception {
		assertRefused(edited(backup -> first(backup, "transactions").put("categoryId", salary)),
				"transactions[0] has a category of the wrong kind");
		assertRefused(edited(backup -> array(backup, "categories")
			.forEach(category -> ((ObjectNode) category).put("system", false))), "Uncategorised category is missing");
	}

	/** Only the database notices these, after the old data has been deleted. */
	@Test
	void refusesInconsistentEntries() throws Exception {
		assertRefused(edited(backup -> first(backup, "transactions").put("accountId", 999)), "belong together");
		assertRefused(edited(backup -> first(backup, "transactions").put("categoryId", 999)), "belong together");
		assertRefused(edited(backup -> first(backup, "transactions").put("toAccountId", 12)), "belong together");
		assertRefused(edited(backup -> first(backup, "accounts").put("name", "sbi")), "duplicated");
		assertRefused(edited(backup -> first(backup, "gpayAccountMatches").put("accountId", 999)), "belong together");
	}

	private void assertRefused(String file, String message) throws Exception {
		String before = withoutDate(download());
		restore(file).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.detail").value(containsString(message)));
		assertThat(withoutDate(download())).isEqualTo(before);
	}

	private String download() throws Exception {
		return mvc.perform(get(URL).with(user("asha")))
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
	}

	private ResultActions restore(String file) throws Exception {
		return mvc.perform(post(URL + "/restore").with(user("asha"))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(file));
	}

	private String edited(Consumer<ObjectNode> change) throws Exception {
		ObjectNode backup = (ObjectNode) json.readTree(download());
		change.accept(backup);
		return backup.toString();
	}

	private String withoutDate(String backup) {
		return ((ObjectNode) json.readTree(backup)).without("createdAt").toString();
	}

	private static ArrayNode array(ObjectNode backup, String name) {
		return (ArrayNode) backup.get(name);
	}

	private static ObjectNode first(ObjectNode backup, String name) {
		return (ObjectNode) array(backup, name).get(0);
	}

	private long categoryId(String name) {
		return jdbc.queryForObject("SELECT id FROM category WHERE name = ?", Long.class, name);
	}

	private void insertUser() {
		jdbc.update("INSERT INTO app_user (username, password_hash) VALUES ('someone', 'secret-hash')");
	}

}
