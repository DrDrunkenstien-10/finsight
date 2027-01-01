package com.ajadhav.finsight.gpay.service;

import com.ajadhav.finsight.account.model.Account;
import com.ajadhav.finsight.account.repository.AccountRepository;
import com.ajadhav.finsight.common.exception.InvalidFieldException;
import com.ajadhav.finsight.gpay.dto.GpayImportRequest;
import com.ajadhav.finsight.gpay.dto.GpayImportRequest.Match;
import com.ajadhav.finsight.gpay.dto.GpayImportResult;
import com.ajadhav.finsight.gpay.dto.GpayPreview;
import com.ajadhav.finsight.gpay.dto.GpayPreview.BankAccount;
import com.ajadhav.finsight.gpay.dto.GpayPreview.Row;
import com.ajadhav.finsight.gpay.dto.GpayPreview.Total;
import com.ajadhav.finsight.gpay.dto.Statement;
import com.ajadhav.finsight.gpay.dto.Statement.Payment;
import com.ajadhav.finsight.gpay.model.GpayAccountMatch;
import com.ajadhav.finsight.gpay.repository.GpayAccountMatchRepository;
import com.ajadhav.finsight.transaction.dto.TransactionKey;
import com.ajadhav.finsight.transaction.enums.TransactionType;
import com.ajadhav.finsight.transaction.service.TransactionService;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Imports Google Pay statements in two steps: a preview that saves nothing, then the rows the user confirmed. */
@Service
public class GpayImportService {

	private static final Logger log = LoggerFactory.getLogger(GpayImportService.class);

	private final StatementReader reader;

	private final StatementParser parser;

	private final TransactionService transactions;

	private final AccountRepository accounts;

	private final GpayAccountMatchRepository matches;

	public GpayImportService(StatementReader reader, StatementParser parser, TransactionService transactions,
			AccountRepository accounts, GpayAccountMatchRepository matches) {
		this.reader = reader;
		this.parser = parser;
		this.transactions = transactions;
		this.accounts = accounts;
		this.matches = matches;
	}

	/**
	 * Reads a statement and compares it with the stored transactions. Not transactional, because reading the PDF would
	 * block the only database connection.
	 */
	public GpayPreview preview(byte[] pdf) {
		Statement statement = parser.parse(reader.readPages(pdf));
		List<Payment> payments = statement.payments();
		Set<String> stored = transactions
			.findStoredUpiTransactionIds(payments.stream().map(Payment::upiTransactionId).toList());
		List<TransactionKey> enteredByHand = findEnteredByHand(payments);
		List<BankAccount> bankAccounts = payments.stream()
			.flatMap(payment -> Stream.of(payment.bankAccount(), payment.toBankAccount()))
			.filter(Objects::nonNull)
			.distinct()
			.map(name -> new BankAccount(name, findRememberedAccount(name)))
			.toList();
		List<Row> rows = payments.stream()
			.map(payment -> toRow(payment, stored.contains(payment.upiTransactionId()), enteredByHand))
			.toList();
		return new GpayPreview(bankAccounts, rows, statement.unreadable(),
				new Total(statement.sent(), sum(payments, TransactionType.EXPENSE)),
				new Total(statement.received(), sum(payments, TransactionType.INCOME)));
	}

	/** Saves the confirmed rows and remembers the account matches, or saves nothing at all (GPAY-10). */
	@Transactional
	public GpayImportResult importStatement(GpayImportRequest request) {
		transactions.importAll(request.transactions());
		request.matches().forEach(this::remember);
		log.info("Imported {} transactions from Google Pay", request.transactions().size());
		return new GpayImportResult(request.transactions().size());
	}

	private void remember(Match request) {
		Account account = accounts.findById(request.accountId())
			.filter(found -> !found.isArchived())
			.orElseThrow(() -> new InvalidFieldException("matches", "must be to active accounts"));
		GpayAccountMatch match = matches.findByBankAccount(request.bankAccount())
			.orElseGet(() -> new GpayAccountMatch(request.bankAccount()));
		match.setAccount(account);
		matches.save(match);
	}

	/** Null if there is none, or if the account can't be used any more. */
	private Long findRememberedAccount(String bankAccount) {
		return matches.findByBankAccount(bankAccount)
			.map(GpayAccountMatch::getAccount)
			.filter(account -> !account.isArchived())
			.map(Account::getId)
			.orElse(null);
	}

	private List<TransactionKey> findEnteredByHand(List<Payment> payments) {
		if (payments.isEmpty()) {
			return List.of();
		}
		List<LocalDate> dates = payments.stream().map(Payment::date).sorted(Comparator.naturalOrder()).toList();
		return transactions.findKeysWithoutUpiTransactionId(dates.get(0), dates.get(dates.size() - 1));
	}

	private static Row toRow(Payment payment, boolean alreadyImported, List<TransactionKey> enteredByHand) {
		List<Long> duplicateAccountIds = enteredByHand.stream()
			.filter(key -> key.date().equals(payment.date()) && key.amount() == payment.amount()
					&& key.type() == payment.type())
			.map(TransactionKey::accountId)
			.distinct()
			.toList();
		return new Row(payment.upiTransactionId(), payment.date(), payment.type(), payment.description(),
				payment.amount(), payment.bankAccount(), payment.toBankAccount(), alreadyImported, duplicateAccountIds);
	}

	private static long sum(List<Payment> payments, TransactionType type) {
		return payments.stream().filter(payment -> payment.type() == type).mapToLong(Payment::amount).sum();
	}

}
