package com.ajadhav.finsight.gpay.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ajadhav.finsight.IntegrationTest;
import com.ajadhav.finsight.gpay.service.StatementReader;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@ExtendWith(OutputCaptureExtension.class)
class GpayImportControllerTests extends IntegrationTest {

	private static final String URL = "/api/v1/imports/gpay";

	private static final String STATEMENT = """
			Sent
			₹300
			Received
			₹50
			Date & time Transaction details Amount
			01 Nov, 2026
			04:40 PM
			Paid to Corner Store
			UPI reference number: 100000000001
			Paid by Test Bank 1234
			₹250.50
			02 Nov, 2026
			04:40 PM
			Received from Ravi
			UPI reference number: 100000000002
			Paid to Test Bank 1234
			₹50
			03 Nov, 2026
			04:40 PM
			Self transfer to Other Bank 5678
			UPI reference number: 100000000003
			Paid by Test Bank 1234
			₹1,000
			04 Nov, 2026
			Something else
			""";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcTemplate jdbc;

	/** The PDF font in the tests has no rupee sign, so the text of a whole statement is stubbed. */
	@MockitoSpyBean
	private StatementReader reader;

	private long bank;

	private long other;

	private long archived;

	private long uncategorised;

	@BeforeEach
	void setUp() {
		bank = insertAccount("SBI", 0);
		other = insertAccount("BoB", 0);
		archived = insertAccount("Old", 1);
		uncategorised = jdbc.queryForObject("SELECT id FROM category WHERE is_system = 1 AND kind = 'EXPENSE'",
				Long.class);
	}

	@AfterEach
	void cleanUp() {
		jdbc.update("DELETE FROM txn");
		jdbc.update("DELETE FROM account");
	}

	@Test
	void everyRequestNeedsASession() throws Exception {
		mvc.perform(multipart(URL + "/preview").file(file()).with(csrf())).andExpect(status().isUnauthorized());
		mvc.perform(post(URL).with(csrf())).andExpect(status().isUnauthorized());
	}

	@Test
	void previewsAStatementWithoutSavingAnything() throws Exception {
		preview().andExpect(status().isOk())
			.andExpect(jsonPath("$.bankAccounts[*].name", contains("Test Bank 1234", "Other Bank 5678")))
			.andExpect(jsonPath("$.bankAccounts[0].accountId").value(nullValue()))
			.andExpect(jsonPath("$.rows.length()").value(3))
			.andExpect(jsonPath("$.rows[0].upiTransactionId").value("100000000001"))
			.andExpect(jsonPath("$.rows[0].date").value("2026-11-01"))
			.andExpect(jsonPath("$.rows[0].type").value("EXPENSE"))
			.andExpect(jsonPath("$.rows[0].description").value("Corner Store"))
			.andExpect(jsonPath("$.rows[0].amount").value(25_050))
			.andExpect(jsonPath("$.rows[0].bankAccount").value("Test Bank 1234"))
			.andExpect(jsonPath("$.rows[0].alreadyImported").value(false))
			.andExpect(jsonPath("$.rows[0].possibleDuplicateAccountIds", empty()))
			.andExpect(jsonPath("$.rows[1].type").value("INCOME"))
			.andExpect(jsonPath("$.rows[2].type").value("TRANSFER"))
			.andExpect(jsonPath("$.rows[2].toBankAccount").value("Other Bank 5678"))
			.andExpect(jsonPath("$.unreadable[0].text").value("04 Nov, 2026 Something else"))
			.andExpect(jsonPath("$.sent.stated").value(30_000))
			.andExpect(jsonPath("$.sent.read").value(25_050))
			.andExpect(jsonPath("$.received.stated").value(5_000))
			.andExpect(jsonPath("$.received.read").value(5_000));
		assertThat(count("txn")).isZero();
		assertThat(count("gpay_account_match")).isZero();
	}

	@Test
	void refusesAFileThatIsNotAStatement() throws Exception {
		mvc.perform(multipart(URL + "/preview").file(file()).with(user("asha")).with(csrf()))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.detail").value(containsString("can't be read")));
		mvc.perform(multipart(URL + "/preview").with(user("asha")).with(csrf())).andExpect(status().isBadRequest());
	}

	@Test
	void importsRowsAndRecognisesThemNextTime() throws Exception {
		importRows(match("Test Bank 1234", bank), expense("100000000001", bank), transfer("100000000003", bank, other))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.imported").value(2));
		assertThat(jdbc.queryForList("SELECT type || imported || upi_transaction_id FROM txn ORDER BY id", String.class))
			.containsExactly("EXPENSE1100000000001", "TRANSFER1100000000003");
		preview().andExpect(jsonPath("$.rows[*].alreadyImported", contains(true, false, true)))
			// An imported transaction is never a possible duplicate as well.
			.andExpect(jsonPath("$.rows[0].possibleDuplicateAccountIds", empty()));
	}

	@Test
	void logsOnlyTheNumberOfImportedRows(CapturedOutput output) throws Exception {
		importRows(match("Test Bank 1234", bank), expense("100000000001", bank)).andExpect(status().isOk());
		assertThat(output).contains("Imported 1 transactions from Google Pay")
			.doesNotContain("Test Bank", "100000000001", "25050", "Corner Store");
	}

	@Test
	void aPaymentCanOnlyBeImportedOnce() throws Exception {
		importRows("", expense("100000000001", bank)).andExpect(status().isOk());
		importRows("", expense("100000000002", bank), expense("100000000001", bank)).andExpect(status().isConflict());
		importRows("", expense("100000000004", bank), expense("100000000004", bank)).andExpect(status().isConflict());
		assertThat(count("txn")).isEqualTo(1);
	}

	@Test
	void savesNothingIfOneRowIsInvalid() throws Exception {
		importRows(match("Test Bank 1234", bank), expense("100000000001", bank), expense("100000000002", archived))
			.andExpect(status().isBadRequest());
		importRows(match("Test Bank 1234", archived), expense("100000000001", bank)).andExpect(status().isBadRequest());
		importRows("", expense("12345", bank)).andExpect(status().isBadRequest());
		importRows("").andExpect(status().isBadRequest());
		assertThat(count("txn")).isZero();
		assertThat(count("gpay_account_match")).isZero();
	}

	@Test
	void flagsPaymentsThatWereEnteredByHand() throws Exception {
		insertExpense(bank, "2026-11-01", 25_050);
		insertExpense(other, "2026-11-01", 25_051);
		insertExpense(other, "2026-11-02", 5_000);
		preview().andExpect(jsonPath("$.rows[0].possibleDuplicateAccountIds", contains((int) bank)))
			.andExpect(jsonPath("$.rows[1].possibleDuplicateAccountIds", empty()));
	}

	@Test
	void remembersTheAccountOfEachBankAccount() throws Exception {
		importRows(match("Test Bank 1234", bank), expense("100000000001", bank)).andExpect(status().isOk());
		preview().andExpect(jsonPath("$.bankAccounts[0].accountId").value(bank))
			.andExpect(jsonPath("$.bankAccounts[1].accountId").value(nullValue()));
		importRows(match("TEST BANK 1234", other), expense("100000000002", other)).andExpect(status().isOk());
		preview().andExpect(jsonPath("$.bankAccounts[0].accountId").value(other));
		assertThat(count("gpay_account_match")).isEqualTo(1);
		jdbc.update("UPDATE account SET archived = 1 WHERE id = ?", other);
		preview().andExpect(jsonPath("$.bankAccounts[0].accountId").value(nullValue()));
	}

	@Test
	void editingKeepsTheUpiTransactionId() throws Exception {
		importRows("", expense("100000000001", bank)).andExpect(status().isOk());
		long id = jdbc.queryForObject("SELECT id FROM txn", Long.class);
		mvc.perform(put("/api/v1/transactions/" + id).with(user("asha"))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"type": "TRANSFER", "date": "2026-11-05", "amount": 7, "accountId": %d, "toAccountId": %d}"""
				.formatted(bank, other)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.imported").value(true));
		assertThat(jdbc.queryForObject("SELECT upi_transaction_id FROM txn", String.class)).isEqualTo("100000000001");
	}

	private ResultActions preview() throws Exception {
		doReturn(List.of(STATEMENT)).when(reader).readPages(any());
		return mvc.perform(multipart(URL + "/preview").file(file()).with(user("asha")).with(csrf()));
	}

	private static MockMultipartFile file() {
		return new MockMultipartFile("file", "statement.pdf", "application/pdf", "not a pdf".getBytes());
	}

	private ResultActions importRows(String matches, String... rows) throws Exception {
		return mvc.perform(post(URL).with(user("asha"))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"matches\": [%s], \"transactions\": [%s]}".formatted(matches,
					Stream.of(rows).collect(Collectors.joining(",")))));
	}

	private static String match(String bankAccount, long accountId) {
		return "{\"bankAccount\": \"%s\", \"accountId\": %d}".formatted(bankAccount, accountId);
	}

	private String expense(String upiId, long accountId) {
		return """
				{"upiTransactionId": "%s", "details": {"type": "EXPENSE", "date": "2026-11-01", "amount": 25050,
				"accountId": %d, "categoryId": %d, "description": "Corner Store"}}""".formatted(upiId, accountId,
				uncategorised);
	}

	private static String transfer(String upiId, long from, long to) {
		return """
				{"upiTransactionId": "%s", "details": {"type": "TRANSFER", "date": "2026-11-03", "amount": 100000,
				"accountId": %d, "toAccountId": %d}}""".formatted(upiId, from, to);
	}

	private long insertAccount(String name, int isArchived) {
		return jdbc.queryForObject("INSERT INTO account (name, type, archived) VALUES (?, 'BANK', ?) RETURNING id",
				Long.class, name, isArchived);
	}

	private void insertExpense(long accountId, String date, long amount) {
		jdbc.update("INSERT INTO txn (type, txn_date, amount, account_id, category_id) VALUES ('EXPENSE', ?, ?, ?, ?)",
				date, amount, accountId, uncategorised);
	}

	private long count(String table) {
		return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
	}

}
