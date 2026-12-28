package com.ajadhav.finsight.gpay.service;

import com.ajadhav.finsight.gpay.dto.Statement;
import com.ajadhav.finsight.gpay.dto.Statement.Payment;
import com.ajadhav.finsight.gpay.dto.UnreadableRow;
import com.ajadhav.finsight.gpay.exception.InvalidStatementException;
import com.ajadhav.finsight.transaction.enums.TransactionType;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Finds the payments in the text of a Google Pay statement. A row looks like this:
 *
 * <pre>
 * 01 Nov, 2026
 * 04:40 PM
 * Paid to Corner Store
 * UPI reference number: 123456789012
 * Paid by State Bank of India 1234
 * ₹1,234.50
 * </pre>
 *
 * The wording of received payments and self transfers is an assumption. A row that doesn't fit is reported as
 * unreadable rather than guessed at.
 */
@Component
public class StatementParser {

	/** Above the rows on every page. */
	private static final String TABLE_HEADER = "Date & time Transaction details Amount";

	private static final Pattern DATE = Pattern.compile("(\\d{1,2}) ([A-Z][a-z]{2})[a-z]?, (\\d{4})");

	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH)
		.withResolverStyle(ResolverStyle.STRICT);

	private static final Pattern TIME = Pattern.compile("\\d{1,2}:\\d{2} [AaPp][Mm]");

	private static final Pattern TITLE = Pattern.compile("(Paid to|Received from|Self transfer to) (.+)");

	private static final Pattern UPI_ID = Pattern.compile("UPI (?:reference number|transaction ID): ?(\\d{12})");

	/** A bank account is the bank's name and the last four digits. */
	private static final Pattern PAID_BY = Pattern.compile("Paid by (.+ \\d{4})");

	private static final Pattern RECEIVED_IN = Pattern.compile("(?:Paid to|Received (?:by|in)|Credited to) (.+ \\d{4})");

	private static final Pattern BANK_ACCOUNT = Pattern.compile(".+ \\d{4}");

	/** The length limit keeps the number of paise within a long. */
	private static final Pattern AMOUNT = Pattern.compile("₹ ?(\\d[\\d,]{0,14})(?:\\.(\\d{1,2}))?");

	/** Reads the text of the pages, in order. */
	public Statement parse(List<String> pages) {
		List<String> beforeTable = new ArrayList<>();
		List<List<String>> rows = new ArrayList<>();
		boolean found = false;
		for (String page : pages) {
			List<String> lines = page.lines().map(StatementParser::normalise).filter(line -> !line.isEmpty()).toList();
			int header = lines.indexOf(TABLE_HEADER);
			if (header < 0) {
				continue;
			}
			if (!found) {
				beforeTable.addAll(lines.subList(0, header));
				found = true;
			}
			for (String line : lines.subList(header + 1, lines.size())) {
				// A row may continue on the next page.
				if (rows.isEmpty() || DATE.matcher(line).matches()) {
					rows.add(new ArrayList<>());
				}
				rows.get(rows.size() - 1).add(line);
			}
		}
		if (!found) {
			throw new InvalidStatementException("This isn't a Google Pay transaction statement.");
		}

		List<Payment> payments = new ArrayList<>();
		List<UnreadableRow> unreadable = new ArrayList<>();
		Set<String> ids = new HashSet<>();
		for (List<String> row : rows) {
			try {
				Payment payment = parseRow(row);
				if (!ids.add(payment.upiTransactionId())) {
					throw new UnreadableException("Another row has the same UPI transaction ID");
				}
				payments.add(payment);
			}
			catch (UnreadableException ex) {
				unreadable.add(new UnreadableRow(String.join(" ", row), ex.getMessage()));
			}
		}
		return new Statement(findTotal("Sent", beforeTable), findTotal("Received", beforeTable), payments, unreadable);
	}

	private static Payment parseRow(List<String> row) throws UnreadableException {
		LocalDate date = parseDate(row.get(0));
		int start = row.size() > 1 && TIME.matcher(row.get(1)).matches() ? 2 : 1;
		int upiLine = start;
		while (upiLine < row.size() && !row.get(upiLine).startsWith("UPI ")) {
			upiLine++;
		}
		// A long name continues on the next line.
		Matcher title = TITLE.matcher(String.join(" ", row.subList(start, upiLine)));
		if (!title.matches()) {
			throw new UnreadableException("Not a payment, a received payment or a self transfer");
		}
		Matcher upiId = UPI_ID.matcher(upiLine < row.size() ? row.get(upiLine) : "");
		if (!upiId.matches()) {
			throw new UnreadableException("No UPI transaction ID");
		}
		Long amount = parseAmount(row.get(row.size() - 1));
		if (amount == null || amount == 0) {
			throw new UnreadableException("No valid amount");
		}
		String bankLine = String.join(" ", row.subList(upiLine + 1, row.size() - 1));
		String name = title.group(2);
		return switch (title.group(1)) {
			case "Paid to" -> new Payment(date, TransactionType.EXPENSE, name, amount, upiId.group(1),
					findBankAccount(PAID_BY, bankLine), null);
			case "Received from" -> new Payment(date, TransactionType.INCOME, name, amount, upiId.group(1),
					findBankAccount(RECEIVED_IN, bankLine), null);
			default -> new Payment(date, TransactionType.TRANSFER, "Self transfer", amount, upiId.group(1),
					findBankAccount(PAID_BY, bankLine), BANK_ACCOUNT.matcher(name).matches() ? name : null);
		};
	}

	private static LocalDate parseDate(String line) throws UnreadableException {
		Matcher date = DATE.matcher(line);
		if (date.matches()) {
			try {
				return LocalDate.parse("%s %s %s".formatted(date.group(1), date.group(2), date.group(3)), DATE_FORMAT);
			}
			catch (DateTimeParseException ex) {
				// Reported below.
			}
		}
		throw new UnreadableException("No valid date");
	}

	private static String findBankAccount(Pattern pattern, String line) throws UnreadableException {
		Matcher matcher = pattern.matcher(line);
		if (!matcher.matches()) {
			throw new UnreadableException("No bank account");
		}
		return matcher.group(1);
	}

	/** The amount on the line below a label, or null. */
	private static Long findTotal(String label, List<String> lines) {
		int index = lines.indexOf(label);
		return index < 0 || index + 1 == lines.size() ? null : parseAmount(lines.get(index + 1));
	}

	/** In paise, or null if the line isn't an amount. Never uses floating point. */
	private static Long parseAmount(String line) {
		Matcher amount = AMOUNT.matcher(line);
		if (!amount.matches()) {
			return null;
		}
		String paise = amount.group(2) == null ? "00" : (amount.group(2) + "0").substring(0, 2);
		return Long.valueOf(amount.group(1).replace(",", "") + paise);
	}

	/** Collapses every kind of space, including non-breaking ones. */
	private static String normalise(String line) {
		return line.replaceAll("[\\s\\p{Z}]+", " ").strip();
	}

	/** Why a row can't be imported, in words for the user. */
	private static final class UnreadableException extends Exception {

		UnreadableException(String reason) {
			super(reason);
		}

	}

}
