package com.ajadhav.finsight.gpay.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ajadhav.finsight.gpay.dto.Statement;
import com.ajadhav.finsight.gpay.dto.Statement.Payment;
import com.ajadhav.finsight.gpay.dto.UnreadableRow;
import com.ajadhav.finsight.gpay.exception.InvalidStatementException;
import com.ajadhav.finsight.transaction.enums.TransactionType;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class StatementParserTests {

	private static final String FIRST_PAGE = """
			Transaction statement
			9000000000,
			asha@example.com
			Note: This statement reflects payments made by you. Self transfer payments are not included in the total money paid and
			received. Deleted activity will not show up in this statement.
			Page 1 of 2
			Transaction statement period
			01 November 2026 - 30 November 2026
			Sent
			₹1,384.50
			Received
			₹0
			Date & time Transaction details Amount
			""";

	private static final String NEXT_PAGE = """
			Transaction statement
			9000000000,
			asha@example.com
			Page 2 of 2
			Date & time Transaction details Amount
			""";

	private final StatementParser parser = new StatementParser();

	@Test
	void readsPaymentsFromEveryPage() {
		Statement statement = parser.parse(List.of(
				FIRST_PAGE + row("01 Nov, 2026", "Paid to Corner Store", "100000000001", "₹1,234.50"),
				NEXT_PAGE + row("30 Nov, 2026", "Paid to Metro Card 42", "100000000002", "₹150")));
		assertThat(statement).isEqualTo(new Statement(138_450L, 0L,
				List.of(payment(1, "Corner Store", 123_450, "100000000001"),
						payment(30, "Metro Card 42", 15_000, "100000000002")),
				List.of()));
	}

	@Test
	void readsARowThatIsSplitAcrossPages() {
		Statement statement = parser.parse(List.of(FIRST_PAGE + "01 Nov, 2026\n04:40 PM\nPaid to Corner Store\n",
				NEXT_PAGE + "UPI reference number: 100000000001\nPaid by Test Bank 1234\n₹5\n"));
		assertThat(statement.payments()).containsExactly(payment(1, "Corner Store", 500, "100000000001"));
	}

	@Test
	void joinsLongNamesAndUnusualSpaces() {
		Statement statement = parse("01 Nov, 2026\n12:05 AM\nPaid to A Very Long\nShop\u00a0Name\n"
				+ "UPI transaction ID: 100000000001\nPaid by Test\nBank  1234\n₹ 5\n");
		assertThat(statement.payments()).containsExactly(payment(1, "A Very Long Shop Name", 500, "100000000001"));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "₹1 | 100", "₹0.05 | 5", "₹10.5 | 1050", "₹1,15,000.15 | 11500015",
			"₹12,34,56,789 | 12345678900" })
	void readsAmountsExactly(String text, long paise) {
		Statement statement = parse(row("01 Nov, 2026", "Paid to Shop", "100000000001", text));
		assertThat(statement.payments()).extracting(Payment::amount).containsExactly(paise);
	}

	@ParameterizedTest
	@ValueSource(strings = { "Paid to Test Bank 1234", "Received by Test Bank 1234", "Received in Test Bank 1234",
			"Credited to Test Bank 1234" })
	void moneyReceivedIsIncome(String bankLine) {
		Statement statement = parse("05 Nov, 2026\n09:00 AM\nReceived from Ravi\nUPI transaction ID: 100000000001\n"
				+ bankLine + "\n₹20\n");
		assertThat(statement.payments()).containsExactly(new Payment(LocalDate.of(2026, 11, 5), TransactionType.INCOME,
				"Ravi", 2_000, "100000000001", "Test Bank 1234", null));
	}

	@ParameterizedTest
	@CsvSource({ "Other Bank 5678, Other Bank 5678", "my savings," })
	void selfTransfersNameTheDestinationIfItIsABankAccount(String destination, String toBankAccount) {
		Statement statement = parse(row("01 Nov, 2026", "Self transfer to " + destination, "100000000001", "₹20"));
		assertThat(statement.payments()).containsExactly(new Payment(LocalDate.of(2026, 11, 1),
				TransactionType.TRANSFER, "Self transfer", 2_000, "100000000001", "Test Bank 1234", toBankAccount));
	}

	@Test
	void reportsBadRowsAndKeepsTheOthers() {
		Statement statement = parse(row("31 Nov, 2026", "Paid to Shop", "100000000001", "₹1")
				+ row("01 Nov, 2026", "Refund of Shop", "100000000002", "₹1")
				+ row("01 Nov, 2026", "Paid to Shop", "12345", "₹1")
				+ row("01 Nov, 2026", "Paid to Shop", "100000000004", "1")
				+ row("01 Nov, 2026", "Paid to Shop", "100000000005", "₹0")
				+ "01 Nov, 2026\n04:40 PM\nPaid to Shop\nUPI reference number: 100000000006\n₹1\n"
				+ "01 Nov, 2026\n" + row("01 Nov, 2026", "Paid to Shop", "100000000007", "₹1")
				+ row("02 Nov, 2026", "Paid to Shop", "100000000007", "₹1"));
		assertThat(statement.payments()).containsExactly(payment(1, "Shop", 100, "100000000007"));
		assertThat(statement.unreadable()).extracting(UnreadableRow::reason)
			.containsExactly("No valid date", "Not a payment, a received payment or a self transfer",
					"No UPI transaction ID", "No valid amount", "No valid amount", "No bank account",
					"Not a payment, a received payment or a self transfer",
					"Another row has the same UPI transaction ID");
		assertThat(statement.unreadable().get(0).text()).isEqualTo(
				"31 Nov, 2026 04:40 PM Paid to Shop UPI reference number: 100000000001 Paid by Test Bank 1234 ₹1");
	}

	@Test
	void totalsAreOptional() {
		Statement statement = parser.parse(List.of(NEXT_PAGE));
		assertThat(statement).isEqualTo(new Statement(null, null, List.of(), List.of()));
	}

	@Test
	void refusesOtherDocuments() {
		assertThatThrownBy(() -> parser.parse(List.of("Bank statement\n01 Nov, 2026\n₹100")))
			.isInstanceOf(InvalidStatementException.class)
			.hasMessageContaining("isn't a Google Pay");
	}

	private Statement parse(String rows) {
		return parser.parse(List.of(FIRST_PAGE + rows));
	}

	private static String row(String date, String title, String upiId, String amount) {
		return "%s\n04:40 PM\n%s\nUPI reference number: %s\nPaid by Test Bank 1234\n%s\n".formatted(date, title, upiId,
				amount);
	}

	private static Payment payment(int day, String name, long amount, String upiId) {
		return new Payment(LocalDate.of(2026, 11, day), TransactionType.EXPENSE, name, amount, upiId, "Test Bank 1234",
				null);
	}

}
