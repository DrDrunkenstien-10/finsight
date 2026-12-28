package com.ajadhav.finsight.transaction.repository;

import com.ajadhav.finsight.transaction.model.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TransactionRepository
		extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

	/** Loads the accounts and categories in the same query, because every row shows their names. */
	@Override
	@EntityGraph(attributePaths = { "account", "toAccount", "category" })
	Page<Transaction> findAll(Specification<Transaction> specification, Pageable pageable);

}
