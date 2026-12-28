package com.ajadhav.finsight.account.service;

import com.ajadhav.finsight.account.dto.AccountRequest;
import com.ajadhav.finsight.account.dto.AccountResponse;
import com.ajadhav.finsight.account.exception.AccountInUseException;
import com.ajadhav.finsight.account.exception.AccountNotFoundException;
import com.ajadhav.finsight.account.model.Account;
import com.ajadhav.finsight.account.repository.AccountRepository;
import com.ajadhav.finsight.account.repository.AccountRepository.Activity;
import com.ajadhav.finsight.common.exception.InvalidFieldException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages the accounts. Each transaction holds the only database connection, so nothing can change between a check
 * and the write that follows it.
 */
@Service
public class AccountService {

	private final AccountRepository accounts;

	public AccountService(AccountRepository accounts) {
		this.accounts = accounts;
	}

	/** Every account by name with its current balance, archived accounts last. */
	@Transactional(readOnly = true)
	public List<AccountResponse> list() {
		Map<Long, Activity> activities = accounts.sumTransactions(null)
			.stream()
			.collect(Collectors.toMap(Activity::getAccountId, Function.identity()));
		return accounts.findAllByOrderByArchivedAscNameAsc()
			.stream()
			.map(account -> toResponse(account, activities.get(account.getId())))
			.toList();
	}

	/** Adds an account. Its name must be new, also among archived accounts (ACC-7). */
	@Transactional
	public AccountResponse create(AccountRequest request) {
		if (accounts.existsByName(request.name())) {
			throw nameTaken();
		}
		Account account = accounts.save(new Account(request.name(), request.type(), request.openingBalance()));
		return new AccountResponse(account, 0, 0);
	}

	/** Changes an account's name, type and opening balance (ACC-4). */
	@Transactional
	public AccountResponse update(long id, AccountRequest request) {
		Account account = find(id);
		if (accounts.existsByNameAndIdNot(request.name(), id)) {
			throw nameTaken();
		}
		account.setName(request.name());
		account.setType(request.type());
		account.setOpeningBalance(request.openingBalance());
		return toResponse(account, activityOf(id));
	}

	/** Archives or restores an account. Does nothing if it already is in that state. */
	@Transactional
	public AccountResponse setArchived(long id, boolean archived) {
		Account account = find(id);
		account.setArchived(archived);
		return toResponse(account, activityOf(id));
	}

	/** Deletes an account, unless it has transactions (ACC-5). */
	@Transactional
	public void delete(long id) {
		Account account = find(id);
		if (activityOf(id).getTotal() > 0) {
			throw new AccountInUseException();
		}
		accounts.delete(account);
	}

	private Account find(long id) {
		return accounts.findById(id).orElseThrow(AccountNotFoundException::new);
	}

	private Activity activityOf(long id) {
		return accounts.sumTransactions(id).get(0);
	}

	private static AccountResponse toResponse(Account account, Activity activity) {
		return new AccountResponse(account, activity.getMovement(), activity.getTotal());
	}

	private static InvalidFieldException nameTaken() {
		return new InvalidFieldException("name", "is already used");
	}

}
