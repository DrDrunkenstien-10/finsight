package com.ajadhav.finsight.transaction.repository;

import com.ajadhav.finsight.transaction.dto.TransactionKey;
import com.ajadhav.finsight.transaction.model.Transaction;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

	/** Those of the given UPI transaction IDs that are already stored. */
	@Query("SELECT t.upiTransactionId FROM Transaction t WHERE t.upiTransactionId IN :ids")
	Set<String> findStoredUpiTransactionIds(Collection<String> ids);

	/** The transactions between two dates, inclusive, that have no UPI transaction ID. */
	@Query("""
			SELECT new com.ajadhav.finsight.transaction.dto.TransactionKey(t.account.id, t.date, t.amount, t.type)
			FROM Transaction t
			WHERE t.upiTransactionId IS NULL AND t.date BETWEEN :from AND :to""")
	List<TransactionKey> findKeysWithoutUpiTransactionId(LocalDate from, LocalDate to);

}
