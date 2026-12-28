package com.ajadhav.finsight.transaction.dto;

import com.ajadhav.finsight.transaction.enums.TransactionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;

/**
 * Which transactions to list. Everything is optional.
 *
 * @param from the first date to include
 * @param to the last date to include
 * @param accountId also matches transfers into the account
 * @param q text to find in the description or note
 * @param page starts at 0
 */
public record TransactionFilter(@DateTimeFormat(iso = ISO.DATE) LocalDate from,
		@DateTimeFormat(iso = ISO.DATE) LocalDate to, Long accountId, Long categoryId, TransactionType type, String q,
		@Min(0) @Max(MAX_PAGE) Integer page, @Min(1) @Max(100) Integer size) {

	/** Keeps the row offset within an int. */
	private static final int MAX_PAGE = 10_000_000;

	private static final int DEFAULT_SIZE = 50;

	public TransactionFilter {
		page = page == null ? 0 : page;
		size = size == null ? DEFAULT_SIZE : size;
	}

}
