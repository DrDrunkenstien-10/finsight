package com.ajadhav.finsight.transaction.service;

import com.ajadhav.finsight.transaction.enums.TransactionType;
import com.ajadhav.finsight.transaction.model.Transaction;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

/** Writes transactions as a CSV file for spreadsheets (DATA-3). */
final class TransactionCsvWriter {

	private static final CSVFormat FORMAT = CSVFormat.EXCEL.builder()
		.setHeader("Date", "Type", "Amount (INR)", "Account", "To account", "Category", "Description", "Note",
				"UPI transaction ID", "Imported")
		.get();

	/** Without it, Excel doesn't recognise UTF-8. */
	private static final char BYTE_ORDER_MARK = '\uFEFF';

	/** Text that starts with one of these is run as a formula. */
	private static final String FORMULA_STARTS = "=+-@\t\r";

	private TransactionCsvWriter() {
	}

	/** Keeps the given order. Without transactions, the file has just the header. */
	static byte[] write(List<Transaction> transactions) {
		StringBuilder csv = new StringBuilder().append(BYTE_ORDER_MARK);
		try (CSVPrinter printer = new CSVPrinter(csv, FORMAT)) {
			for (Transaction txn : transactions) {
				printer.printRecord(txn.getDate(), label(txn.getType()), BigDecimal.valueOf(txn.getAmount(), 2),
						text(txn.getAccount().getName()),
						txn.getToAccount() == null ? null : text(txn.getToAccount().getName()),
						txn.getCategory() == null ? null : text(txn.getCategory().getName()),
						text(txn.getDescription()), text(txn.getNote()), txn.getUpiTransactionId(),
						txn.isImported() ? "Yes" : "No");
			}
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		return csv.toString().getBytes(StandardCharsets.UTF_8);
	}

	/** Marks a would-be formula as text, because names in statements are chosen by other people. */
	private static String text(String value) {
		boolean formula = value != null && !value.isEmpty() && FORMULA_STARTS.indexOf(value.charAt(0)) >= 0;
		return formula ? "'" + value : value;
	}

	private static String label(TransactionType type) {
		return switch (type) {
			case INCOME -> "Income";
			case EXPENSE -> "Expense";
			case TRANSFER -> "Transfer";
		};
	}

}
