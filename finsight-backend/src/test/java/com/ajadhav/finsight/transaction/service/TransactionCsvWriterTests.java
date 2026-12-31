package com.ajadhav.finsight.transaction.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ajadhav.finsight.account.enums.AccountType;
import com.ajadhav.finsight.account.model.Account;
import com.ajadhav.finsight.category.enums.CategoryKind;
import com.ajadhav.finsight.category.model.Category;
import com.ajadhav.finsight.transaction.enums.TransactionType;
import com.ajadhav.finsight.transaction.model.Transaction;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TransactionCsvWriterTests {

	private static final String HEADER = "\uFEFFDate,Type,Amount (INR),Account,To account,Category,Description,Note,"
			+ "UPI transaction ID,Imported\r\n";

	@Test
	void writesEachType() {
		Transaction expense = transaction(TransactionType.EXPENSE, 125_050, "Big Bazaar", "weekly");
		expense.setCategory(new Category("Groceries", CategoryKind.EXPENSE));
		expense.setImported(true);
		expense.setUpiTransactionId("012345678901");
		Transaction income = transaction(TransactionType.INCOME, 5_000_000, null, null);
		income.setCategory(new Category("Salary", CategoryKind.INCOME));
		Transaction transfer = transaction(TransactionType.TRANSFER, 200_000, null, null);
		transfer.setToAccount(account("Cash"));

		assertThat(write(expense, income, transfer)).isEqualTo(HEADER
				+ "2026-12-26,Expense,1250.50,SBI,,Groceries,Big Bazaar,weekly,012345678901,Yes\r\n"
				+ "2026-12-26,Income,50000.00,SBI,,Salary,,,,No\r\n"
				+ "2026-12-26,Transfer,2000.00,SBI,Cash,,,,,No\r\n");
	}

	@Test
	void withoutTransactionsThereIsJustTheHeader() {
		assertThat(write()).isEqualTo(HEADER);
	}

	@ParameterizedTest
	@CsvSource({ "1, 0.01", "100, 1.00", "100000000000000, 1000000000000.00" })
	void writesAmountsExactly(long paise, String rupees) {
		assertThat(write(transaction(TransactionType.EXPENSE, paise, null, null))).contains(",Expense," + rupees + ",");
	}

	@Test
	void quotesSpecialCharactersAndKeepsOtherScripts() {
		assertThat(write(transaction(TransactionType.EXPENSE, 1, "Tea, \"chai\"", "one\ntwo")))
			.contains(",\"Tea, \"\"chai\"\"\",\"one\ntwo\",");
		assertThat(write(transaction(TransactionType.EXPENSE, 1, "किराना ₹", null))).contains(",किराना ₹,");
	}

	@ParameterizedTest
	@ValueSource(strings = { "=1+1", "+91 98", "-5", "@SUM(A1)", "\t=1", "\r=1" })
	void marksFormulasAsText(String text) {
		Transaction transaction = transaction(TransactionType.EXPENSE, 1, text, text);
		transaction.setAccount(account(text));
		transaction.setToAccount(account(text));
		transaction.setCategory(new Category(text, CategoryKind.EXPENSE));
		assertThat(write(transaction).split("'" + Pattern.quote(text), -1)).hasSize(6);
	}

	@Test
	void leavesOtherTextAlone() {
		assertThat(write(transaction(TransactionType.EXPENSE, 1, "a=b", "x-y"))).contains(",a=b,x-y,");
	}

	private static String write(Transaction... transactions) {
		return new String(TransactionCsvWriter.write(List.of(transactions)), StandardCharsets.UTF_8);
	}

	private static Transaction transaction(TransactionType type, long amount, String description, String note) {
		Transaction transaction = new Transaction();
		transaction.setType(type);
		transaction.setDate(LocalDate.of(2026, 12, 26));
		transaction.setAmount(amount);
		transaction.setAccount(account("SBI"));
		transaction.setDescription(description);
		transaction.setNote(note);
		return transaction;
	}

	private static Account account(String name) {
		return new Account(name, AccountType.BANK, 0);
	}

}
