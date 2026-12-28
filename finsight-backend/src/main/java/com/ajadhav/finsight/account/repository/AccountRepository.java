package com.ajadhav.finsight.account.repository;

import com.ajadhav.finsight.account.model.Account;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Names are compared ignoring case, because the column is {@code COLLATE NOCASE}. */
public interface AccountRepository extends JpaRepository<Account, Long> {

	/** By name, with the archived accounts last. */
	List<Account> findAllByOrderByArchivedAscNameAsc();

	boolean existsByName(String name);

	boolean existsByNameAndIdNot(String name, Long id);

	/**
	 * Sums up the transactions of each account, including transfers into it. Not a native query: there, the driver takes
	 * the type of a column from its first row, so that a small sum there would cut off larger ones.
	 * @param id the only account to include, or null for all
	 */
	@Query("""
			SELECT a.id AS accountId,
			       COUNT(t.id) AS total,
			       COALESCE(SUM(CASE
			         WHEN t.type = INCOME THEN t.amount
			         WHEN t.type = TRANSFER AND t.toAccount.id = a.id THEN t.amount
			         ELSE -t.amount
			       END), 0L) AS movement
			FROM Account a
			LEFT JOIN Transaction t ON t.account.id = a.id OR t.toAccount.id = a.id
			WHERE :id IS NULL OR a.id = :id
			GROUP BY a.id""")
	List<Activity> sumTransactions(Long id);

	/** One row of {@link #sumTransactions(Long)}. */
	interface Activity {

		Long getAccountId();

		Long getTotal();

		/** In paise, without the opening balance. */
		Long getMovement();

	}

}
