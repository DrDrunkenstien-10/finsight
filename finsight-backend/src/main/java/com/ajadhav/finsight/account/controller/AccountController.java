package com.ajadhav.finsight.account.controller;

import com.ajadhav.finsight.account.dto.AccountRequest;
import com.ajadhav.finsight.account.dto.AccountResponse;
import com.ajadhav.finsight.account.service.AccountService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lists, adds, edits, archives, restores and deletes accounts. */
@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

	private final AccountService accounts;

	public AccountController(AccountService accounts) {
		this.accounts = accounts;
	}

	/** Active and archived accounts in one list, by name with archived ones last. */
	@GetMapping
	public List<AccountResponse> list() {
		return accounts.list();
	}

	/** Adds an account. */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public AccountResponse create(@Valid @RequestBody AccountRequest body) {
		return accounts.create(body);
	}

	/** Replaces an account's name, type and opening balance. */
	@PutMapping("/{id}")
	public AccountResponse update(@PathVariable long id, @Valid @RequestBody AccountRequest body) {
		return accounts.update(id, body);
	}

	/** Hides an account from entry forms and the accounts total. */
	@PostMapping("/{id}/archive")
	public AccountResponse archive(@PathVariable long id) {
		return accounts.setArchived(id, true);
	}

	/** Makes an archived account active again. */
	@PostMapping("/{id}/restore")
	public AccountResponse restore(@PathVariable long id) {
		return accounts.setArchived(id, false);
	}

	/** Deletes an account without transactions. */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable long id) {
		accounts.delete(id);
	}

}
