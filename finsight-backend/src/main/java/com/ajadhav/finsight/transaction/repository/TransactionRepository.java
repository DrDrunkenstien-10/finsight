package com.ajadhav.finsight.transaction.repository;

import com.ajadhav.finsight.transaction.dto.CategoryTotal;
import com.ajadhav.finsight.transaction.dto.TransactionKey;
import com.ajadhav.finsight.transaction.model.Transaction;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface TransactionRepository
		extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

	/** Loads the accounts and categories in the same query, because every row shows their names. */
	@Override
	@EntityGraph(attributePaths = { "account", "toAccount", "category" })
	Page<Transaction> findAll(Specification<Transaction> specification, Pageable pageable);

	/** Loads the accounts and categories in the same query, as above. */
	@Override
	@EntityGraph(attributePaths = { "account", "toAccount", "category" })
	List<Transaction> findAll(Specification<Transaction> specification, Sort sort);

	/** Those of the given UPI transaction IDs that are already stored. */
	@Query("SELECT t.upiTransactionId FROM Transaction t WHERE t.upiTransactionId IN :ids")
	Set<String> findStoredUpiTransactionIds(Collection<String> ids);

	/** The transactions between two dates, inclusive, that have no UPI transaction ID. */
	@Query("""
			SELECT new com.ajadhav.finsight.transaction.dto.TransactionKey(t.account.id, t.date, t.amount, t.type)
			FROM Transaction t
			WHERE t.upiTransactionId IS NULL AND t.date BETWEEN :from AND :to""")
	List<TransactionKey> findKeysWithoutUpiTransactionId(LocalDate from, LocalDate to);

	/** Leaves out transfers, which have no category, and categories without transactions between the dates. */
	@Query("""
			SELECT new com.ajadhav.finsight.transaction.dto.CategoryTotal(c.id, c.name, t.type, SUM(t.amount))
			FROM Transaction t JOIN t.category c
			WHERE t.date BETWEEN :from AND :to
			GROUP BY c.id, c.name, t.type
			ORDER BY SUM(t.amount) DESC, c.name""")
	List<CategoryTotal> sumByCategory(LocalDate from, LocalDate to);

	/**
	 * Leaves out months without income or expenses. Not a native query: there, the driver takes the type of a column
	 * from its first row, so that a small sum there would cut off larger ones.
	 */
	@Query("""
			SELECT SUBSTRING(CAST(t.date AS String), 1, 7) AS month,
			       SUM(CASE WHEN t.type = INCOME THEN t.amount ELSE 0L END) AS income,
			       SUM(CASE WHEN t.type = EXPENSE THEN t.amount ELSE 0L END) AS expenses
			FROM Transaction t
			WHERE t.type <> TRANSFER AND t.date BETWEEN :from AND :to
			GROUP BY SUBSTRING(CAST(t.date AS String), 1, 7)""")
	List<MonthTotal> sumByMonth(LocalDate from, LocalDate to);

	/** One row of {@link #sumByMonth(LocalDate, LocalDate)}. Money is in paise. */
	interface MonthTotal {

		/** As {@code YYYY-MM}. */
		String getMonth();

		Long getIncome();

		Long getExpenses();

	}

}
