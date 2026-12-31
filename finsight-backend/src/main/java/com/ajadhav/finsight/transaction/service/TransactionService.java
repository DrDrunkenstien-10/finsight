package com.ajadhav.finsight.transaction.service;

import com.ajadhav.finsight.account.model.Account;
import com.ajadhav.finsight.account.repository.AccountRepository;
import com.ajadhav.finsight.category.enums.CategoryKind;
import com.ajadhav.finsight.category.model.Category;
import com.ajadhav.finsight.category.repository.CategoryRepository;
import com.ajadhav.finsight.common.exception.InvalidFieldException;
import com.ajadhav.finsight.transaction.dto.CategoryTotal;
import com.ajadhav.finsight.transaction.dto.ImportedTransaction;
import com.ajadhav.finsight.transaction.dto.TransactionFilter;
import com.ajadhav.finsight.transaction.dto.TransactionKey;
import com.ajadhav.finsight.transaction.dto.TransactionPage;
import com.ajadhav.finsight.transaction.dto.TransactionRequest;
import com.ajadhav.finsight.transaction.dto.TransactionResponse;
import com.ajadhav.finsight.transaction.enums.TransactionType;
import com.ajadhav.finsight.transaction.exception.AlreadyImportedException;
import com.ajadhav.finsight.transaction.exception.TransactionNotFoundException;
import com.ajadhav.finsight.transaction.model.Transaction;
import com.ajadhav.finsight.transaction.repository.TransactionRepository;
import com.ajadhav.finsight.transaction.repository.TransactionRepository.MonthTotal;
import com.ajadhav.finsight.transaction.repository.TransactionSpecifications;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Manages the transactions, and enforces the rules that the database can't (SCHEMA.md §3.4). */
@Service
public class TransactionService {

	private static final Sort NEWEST_FIRST = Sort.by("date", "id").descending();

	/** The years catch typing mistakes, and keep dates within the four-digit years of the database. */
	private static final int MIN_YEAR = 1900;

	private static final int MAX_YEAR = 2099;

	private final TransactionRepository transactions;

	private final AccountRepository accounts;

	private final CategoryRepository categories;

	public TransactionService(TransactionRepository transactions, AccountRepository accounts,
			CategoryRepository categories) {
		this.transactions = transactions;
		this.accounts = accounts;
		this.categories = categories;
	}

	/** One page of the matching transactions, newest first (TXN-5, TXN-6). */
	@Transactional(readOnly = true)
	public TransactionPage list(TransactionFilter filter) {
		Page<Transaction> page = transactions.findAll(TransactionSpecifications.matching(filter),
				PageRequest.of(filter.page(), filter.size(), NEWEST_FIRST));
		return new TransactionPage(page.map(TransactionResponse::new).getContent(), filter.page(), filter.size(),
				page.getTotalElements());
	}

	/**
	 * Every matching transaction as a CSV file, newest first (DATA-3). Built in memory, because a slow download would
	 * otherwise block the only database connection.
	 * @param filter its page and size are ignored
	 */
	@Transactional(readOnly = true)
	public byte[] exportCsv(TransactionFilter filter) {
		return TransactionCsvWriter
			.write(transactions.findAll(TransactionSpecifications.matching(filter), NEWEST_FIRST));
	}

	/** A single transaction. */
	@Transactional(readOnly = true)
	public TransactionResponse get(long id) {
		return new TransactionResponse(find(id));
	}

	/** Adds a transaction. Its accounts must be active. */
	@Transactional
	public TransactionResponse create(TransactionRequest request) {
		Transaction transaction = new Transaction();
		apply(request, transaction);
		return new TransactionResponse(transactions.save(transaction));
	}

	/**
	 * Adds the payments of a statement, or none of them if one can't be saved (GPAY-10). They follow the same rules as
	 * transactions entered by hand.
	 */
	@Transactional
	public void importAll(List<ImportedTransaction> payments) {
		Set<String> ids = payments.stream().map(ImportedTransaction::upiTransactionId).collect(Collectors.toSet());
		if (ids.size() < payments.size() || !transactions.findStoredUpiTransactionIds(ids).isEmpty()) {
			throw new AlreadyImportedException();
		}
		transactions.saveAll(payments.stream().map(this::toTransaction).toList());
	}

	/** Those of the given UPI transaction IDs that are already stored (GPAY-7). */
	@Transactional(readOnly = true)
	public Set<String> findStoredUpiTransactionIds(Collection<String> ids) {
		return transactions.findStoredUpiTransactionIds(ids);
	}

	/** The transactions between two dates, inclusive, that a statement's payments may duplicate (GPAY-8). */
	@Transactional(readOnly = true)
	public List<TransactionKey> findKeysWithoutUpiTransactionId(LocalDate from, LocalDate to) {
		return transactions.findKeysWithoutUpiTransactionId(from, to);
	}

	/** Income and spending per category between two dates, inclusive, largest first. */
	@Transactional(readOnly = true)
	public List<CategoryTotal> sumByCategory(LocalDate from, LocalDate to) {
		return transactions.sumByCategory(from, to);
	}

	/** Income and spending per month between two dates, inclusive. Leaves out months without either. */
	@Transactional(readOnly = true)
	public List<MonthTotal> sumByMonth(LocalDate from, LocalDate to) {
		return transactions.sumByMonth(from, to);
	}

	/** Replaces a transaction's details, including its type. It may keep an account that is archived by now. */
	@Transactional
	public TransactionResponse update(long id, TransactionRequest request) {
		Transaction transaction = find(id);
		apply(request, transaction);
		return new TransactionResponse(transaction);
	}

	/** Deletes a transaction. */
	@Transactional
	public void delete(long id) {
		transactions.delete(find(id));
	}

	private Transaction toTransaction(ImportedTransaction payment) {
		Transaction transaction = new Transaction();
		apply(payment.details(), transaction);
		transaction.setImported(true);
		transaction.setUpiTransactionId(payment.upiTransactionId());
		return transaction;
	}

	private Transaction find(long id) {
		return transactions.findById(id).orElseThrow(TransactionNotFoundException::new);
	}

	/** Checks everything before it changes the transaction. */
	private void apply(TransactionRequest request, Transaction transaction) {
		int year = request.date().getYear();
		if (year < MIN_YEAR || year > MAX_YEAR) {
			throw new InvalidFieldException("date", "must be between the years %d and %d".formatted(MIN_YEAR, MAX_YEAR));
		}
		Account account = findAccount("accountId", request.accountId(), transaction);
		Account toAccount = findDestination(request, transaction);
		Category category = findCategory(request);

		transaction.setType(request.type());
		transaction.setDate(request.date());
		transaction.setAmount(request.amount());
		transaction.setAccount(account);
		transaction.setToAccount(toAccount);
		transaction.setCategory(category);
		transaction.setDescription(request.description());
		transaction.setNote(request.note());
	}

	private Account findDestination(TransactionRequest request, Transaction transaction) {
		Long id = request.toAccountId();
		if (request.type() != TransactionType.TRANSFER) {
			if (id != null) {
				throw new InvalidFieldException("toAccountId", "is only for transfers");
			}
			return null;
		}
		if (id == null) {
			throw new InvalidFieldException("toAccountId", "is required for a transfer");
		}
		if (id.equals(request.accountId())) {
			throw new InvalidFieldException("toAccountId", "must be a different account");
		}
		return findAccount("toAccountId", id, transaction);
	}

	private Account findAccount(String field, Long id, Transaction transaction) {
		Account account = accounts.findById(id)
			.orElseThrow(() -> new InvalidFieldException(field, "no longer exists"));
		if (account.isArchived() && !uses(transaction, id)) {
			throw new InvalidFieldException(field, "is archived");
		}
		return account;
	}

	private static boolean uses(Transaction transaction, Long accountId) {
		return isAccount(transaction.getAccount(), accountId) || isAccount(transaction.getToAccount(), accountId);
	}

	private static boolean isAccount(Account account, Long id) {
		return account != null && account.getId().equals(id);
	}

	private Category findCategory(TransactionRequest request) {
		Long id = request.categoryId();
		if (request.type() == TransactionType.TRANSFER) {
			if (id != null) {
				throw new InvalidFieldException("categoryId", "is not for transfers");
			}
			return null;
		}
		if (id == null) {
			throw new InvalidFieldException("categoryId", "is required");
		}
		Category category = categories.findById(id)
			.orElseThrow(() -> new InvalidFieldException("categoryId", "no longer exists"));
		CategoryKind kind = request.type() == TransactionType.INCOME ? CategoryKind.INCOME : CategoryKind.EXPENSE;
		if (category.getKind() != kind) {
			throw new InvalidFieldException("categoryId", "must be of the same kind as the transaction");
		}
		return category;
	}

}
