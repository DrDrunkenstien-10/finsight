package com.ajadhav.finsight.transaction.repository;

import com.ajadhav.finsight.transaction.dto.TransactionFilter;
import com.ajadhav.finsight.transaction.model.Transaction;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/** Turns a filter into query conditions. */
public final class TransactionSpecifications {

	private TransactionSpecifications() {
	}

	/** Has a condition only for each filter that is set, so that SQLite can use the matching index. */
	public static Specification<Transaction> matching(TransactionFilter filter) {
		List<Specification<Transaction>> conditions = new ArrayList<>();
		if (filter.from() != null) {
			conditions.add((txn, query, cb) -> cb.greaterThanOrEqualTo(txn.<LocalDate>get("date"), filter.from()));
		}
		if (filter.to() != null) {
			conditions.add((txn, query, cb) -> cb.lessThanOrEqualTo(txn.<LocalDate>get("date"), filter.to()));
		}
		if (filter.accountId() != null) {
			conditions.add((txn, query, cb) -> cb.or(cb.equal(txn.get("account").get("id"), filter.accountId()),
					cb.equal(txn.get("toAccount").get("id"), filter.accountId())));
		}
		if (filter.categoryId() != null) {
			conditions.add((txn, query, cb) -> cb.equal(txn.get("category").get("id"), filter.categoryId()));
		}
		if (filter.type() != null) {
			conditions.add((txn, query, cb) -> cb.equal(txn.get("type"), filter.type()));
		}
		if (filter.q() != null && !filter.q().isBlank()) {
			// SQLite's LIKE already ignores the case of ASCII letters.
			String pattern = "%" + filter.q().strip().replaceAll("[\\\\%_]", "\\\\$0") + "%";
			conditions.add((txn, query, cb) -> cb.or(cb.like(txn.get("description"), pattern, '\\'),
					cb.like(txn.get("note"), pattern, '\\')));
		}
		return Specification.allOf(conditions);
	}

}
