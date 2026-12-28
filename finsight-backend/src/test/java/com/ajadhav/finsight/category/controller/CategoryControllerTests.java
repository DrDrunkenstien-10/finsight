package com.ajadhav.finsight.category.controller;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The tests change only categories they create, because the database and its default categories are shared. */
class CategoryControllerTests extends IntegrationTest {

	private static final String OLD_TIMESTAMP = "2026-01-01T00:00:00.000Z";

	private static final long UNKNOWN = 999_999;

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	private long lastDefaultId;

	@BeforeEach
	void rememberDefaults() {
		lastDefaultId = jdbc.queryForObject("SELECT max(id) FROM category", Long.class);
	}

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE FROM txn");
		jdbc.update("DELETE FROM account");
		jdbc.update("DELETE FROM category WHERE id > ?", lastDefaultId);
	}

	@Test
	void defaultCategoriesExist() {
		for (Object[] expected : new Object[][] { { "INCOME", 7 }, { "EXPENSE", 21 } }) {
			assertThat(jdbc.queryForObject("SELECT count(*) FROM category WHERE kind = ?", Integer.class, expected[0]))
				.isEqualTo(expected[1]);
			assertThat(jdbc.queryForList("SELECT name FROM category WHERE kind = ? AND is_system = 1", String.class,
					expected[0]))
				.containsExactly("Uncategorised");
		}
	}

	@Test
	void listIsSortedByNameWithUncategorisedLast() throws Exception {
		insertCategory("zoo", "INCOME");
		request(get("/api/v1/categories")).andExpect(status().isOk())
			.andExpect(jsonPath("$[?(@.kind == 'INCOME')].name").value(contains("Business", "Gifts", "Interest",
					"Other income", "Refunds", "Salary", "zoo", "Uncategorised")))
			.andExpect(jsonPath("$[?(@.system == true)].name").value(contains("Uncategorised", "Uncategorised")));
	}

	@Test
	void listCountsTransactions() throws Exception {
		long pets = insertCategory("Pets", "EXPENSE");
		insertCategory("Books", "EXPENSE");
		insertTransaction("EXPENSE", pets);
		insertTransaction("EXPENSE", pets);
		request(get("/api/v1/categories"))
			.andExpect(jsonPath("$[?(@.name == 'Pets')].transactionCount").value(2))
			.andExpect(jsonPath("$[?(@.name == 'Books')].transactionCount").value(0));
	}

	@Test
	void everyRequestNeedsASession() throws Exception {
		mvc.perform(get("/api/v1/categories")).andExpect(status().isUnauthorized());
		mvc.perform(delete("/api/v1/categories/1").with(csrf())).andExpect(status().isUnauthorized());
	}

	@Test
	void createTrimsTheName() throws Exception {
		create(" Pets ", "EXPENSE").andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.name").value("Pets"))
			.andExpect(jsonPath("$.kind").value("EXPENSE"))
			.andExpect(jsonPath("$.system").value(false))
			.andExpect(jsonPath("$.transactionCount").value(0));
		assertThat(countNamed("Pets")).isEqualTo(1);
	}

	@Test
	void createLimitsTheLengthOfTheName() throws Exception {
		create("x".repeat(100), "EXPENSE").andExpect(status().isCreated());
		assertFieldError(create("y".repeat(101), "EXPENSE"), "name");
		assertFieldError(create("  ", "EXPENSE"), "name");
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"name\": \"Pets\"}", "{\"name\": \"Pets\", \"kind\": \"TRANSFER\"}" })
	void createNeedsAValidKind(String body) throws Exception {
		request(json(post("/api/v1/categories"), body)).andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
		assertThat(countNamed("Pets")).isZero();
	}

	@Test
	void namesAreUniqueWithinAKindIgnoringCase() throws Exception {
		assertFieldError(create("groceries", "EXPENSE"), "name");
		assertFieldError(create("uncategorised", "EXPENSE"), "name");
		create("Groceries", "INCOME").andExpect(status().isCreated());
	}

	@Test
	void renameChangesTheName() throws Exception {
		long id = insertCategory("Pets", "EXPENSE");
		insertTransaction("EXPENSE", id);
		rename(id, " Animals ").andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value("Animals"))
			.andExpect(jsonPath("$.transactionCount").value(1));
		assertThat(nameOf(id)).isEqualTo("Animals");
	}

	@Test
	void renameCanChangeOnlyTheCase() throws Exception {
		long id = insertCategory("pets", "EXPENSE");
		rename(id, "Pets").andExpect(status().isOk());
		assertThat(nameOf(id)).isEqualTo("Pets");
	}

	@Test
	void renameRefusesInvalidNames() throws Exception {
		long id = insertCategory("Pets", "EXPENSE");
		assertFieldError(rename(id, "groceries"), "name");
		assertFieldError(rename(id, " "), "name");
		assertThat(nameOf(id)).isEqualTo("Pets");
	}

	@Test
	void uncategorisedCannotBeRenamedOrDeleted() throws Exception {
		long id = idOf("Uncategorised", "EXPENSE");
		rename(id, "Misc").andExpect(status().isConflict());
		remove(id, null).andExpect(status().isConflict());
		remove(id, idOf("Other", "EXPENSE")).andExpect(status().isConflict());
		assertThat(nameOf(id)).isEqualTo("Uncategorised");
	}

	@Test
	void anUnknownCategoryIsNotFound() throws Exception {
		rename(UNKNOWN, "Pets").andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
		remove(UNKNOWN, null).andExpect(status().isNotFound());
	}

	@Test
	void anUnusedCategoryCanBeDeleted() throws Exception {
		remove(insertCategory("Pets", "EXPENSE"), null).andExpect(status().isNoContent());
		assertThat(countNamed("Pets")).isZero();
	}

	@Test
	void aCategoryInUseIsNotDeletedWithoutATarget() throws Exception {
		long id = insertCategory("Pets", "EXPENSE");
		long txn = insertTransaction("EXPENSE", id);
		remove(id, null).andExpect(status().isConflict())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
		assertThat(categoryOf(txn)).isEqualTo(id);
	}

	@Test
	void deletingMovesTheTransactions() throws Exception {
		long id = insertCategory("Pets", "EXPENSE");
		long target = insertCategory("Animals", "EXPENSE");
		long other = insertCategory("Books", "EXPENSE");
		long moved = insertTransaction("EXPENSE", id);
		long untouched = insertTransaction("EXPENSE", other);

		remove(id, target).andExpect(status().isNoContent());

		assertThat(countNamed("Pets")).isZero();
		assertThat(categoryOf(moved)).isEqualTo(target);
		assertThat(updatedAt(moved)).isGreaterThan(OLD_TIMESTAMP).matches("\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\d\\.\\d{3}Z");
		assertThat(categoryOf(untouched)).isEqualTo(other);
		assertThat(updatedAt(untouched)).isEqualTo(OLD_TIMESTAMP);
	}

	@Test
	void deletingRefusesAnInvalidTarget() throws Exception {
		long id = insertCategory("Pets", "EXPENSE");
		long txn = insertTransaction("EXPENSE", id);
		for (long target : new long[] { id, idOf("Salary", "INCOME"), UNKNOWN }) {
			assertFieldError(remove(id, target), "moveTo");
			assertThat(categoryOf(txn)).isEqualTo(id);
		}
	}

	private ResultActions create(String name, String kind) throws Exception {
		return request(json(post("/api/v1/categories"), """
				{"name": "%s", "kind": "%s"}""".formatted(name, kind)));
	}

	private ResultActions rename(long id, String name) throws Exception {
		return request(json(put("/api/v1/categories/" + id), """
				{"name": "%s"}""".formatted(name)));
	}

	private ResultActions remove(long id, Long moveTo) throws Exception {
		MockHttpServletRequestBuilder request = delete("/api/v1/categories/" + id);
		return request(moveTo == null ? request : request.queryParam("moveTo", moveTo.toString()));
	}

	private ResultActions request(MockHttpServletRequestBuilder request) throws Exception {
		return mvc.perform(request.with(user("asha")).with(csrf()));
	}

	private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
		return request.contentType(MediaType.APPLICATION_JSON).content(body);
	}

	private static void assertFieldError(ResultActions result, String field) throws Exception {
		result.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.errors.length()").value(1))
			.andExpect(jsonPath("$.errors[0].field").value(field));
	}

	private long insertCategory(String name, String kind) {
		return jdbc.queryForObject("INSERT INTO category (name, kind) VALUES (?, ?) RETURNING id", Long.class, name,
				kind);
	}

	private long insertTransaction(String type, long categoryId) {
		jdbc.update("INSERT INTO account (name, type) VALUES ('Cash', 'CASH') ON CONFLICT DO NOTHING");
		return jdbc.queryForObject("""
				INSERT INTO txn (type, txn_date, amount, account_id, category_id, updated_at)
				SELECT ?, '2026-12-28', 12500, id, ?, ? FROM account RETURNING id""", Long.class, type, categoryId,
				OLD_TIMESTAMP);
	}

	private long idOf(String name, String kind) {
		return jdbc.queryForObject("SELECT id FROM category WHERE name = ? AND kind = ?", Long.class, name, kind);
	}

	private int countNamed(String name) {
		return jdbc.queryForObject("SELECT count(*) FROM category WHERE name = ?", Integer.class, name);
	}

	private String nameOf(long id) {
		return jdbc.queryForObject("SELECT name FROM category WHERE id = ?", String.class, id);
	}

	private long categoryOf(long txn) {
		return jdbc.queryForObject("SELECT category_id FROM txn WHERE id = ?", Long.class, txn);
	}

	private String updatedAt(long txn) {
		return jdbc.queryForObject("SELECT updated_at FROM txn WHERE id = ?", String.class, txn);
	}

}
