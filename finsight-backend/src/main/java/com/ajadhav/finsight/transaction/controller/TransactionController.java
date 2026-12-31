package com.ajadhav.finsight.transaction.controller;

import com.ajadhav.finsight.transaction.dto.TransactionFilter;
import com.ajadhav.finsight.transaction.dto.TransactionPage;
import com.ajadhav.finsight.transaction.dto.TransactionRequest;
import com.ajadhav.finsight.transaction.dto.TransactionResponse;
import com.ajadhav.finsight.transaction.service.TransactionService;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lists, exports, adds, edits and deletes transactions. */
@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

	private final TransactionService transactions;

	public TransactionController(TransactionService transactions) {
		this.transactions = transactions;
	}

	/** One page of the transactions that match every given filter, newest first. */
	@GetMapping
	public TransactionPage list(@Valid @ParameterObject TransactionFilter filter) {
		return transactions.list(filter);
	}

	/** Every transaction that matches the filters as a CSV file, newest first. Ignores the page and size. */
	@GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
	public ResponseEntity<byte[]> export(@Valid @ParameterObject TransactionFilter filter) {
		return ResponseEntity.ok()
			.header(HttpHeaders.CONTENT_DISPOSITION,
					ContentDisposition.attachment().filename("finsight-transactions.csv").build().toString())
			.body(transactions.exportCsv(filter));
	}

	/** A single transaction. */
	@GetMapping("/{id}")
	public TransactionResponse get(@PathVariable long id) {
		return transactions.get(id);
	}

	/** Adds a transaction. */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public TransactionResponse create(@Valid @RequestBody TransactionRequest body) {
		return transactions.create(body);
	}

	/** Replaces a transaction's details. The type can change too. */
	@PutMapping("/{id}")
	public TransactionResponse update(@PathVariable long id, @Valid @RequestBody TransactionRequest body) {
		return transactions.update(id, body);
	}

	/** Deletes a transaction. */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable long id) {
		transactions.delete(id);
	}

}
