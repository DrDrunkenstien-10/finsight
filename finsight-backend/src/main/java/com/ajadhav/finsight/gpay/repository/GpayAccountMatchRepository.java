package com.ajadhav.finsight.gpay.repository;

import com.ajadhav.finsight.gpay.model.GpayAccountMatch;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** Bank accounts are compared ignoring case, because the column is {@code COLLATE NOCASE}. */
public interface GpayAccountMatchRepository extends JpaRepository<GpayAccountMatch, Long> {

	@EntityGraph(attributePaths = "account")
	Optional<GpayAccountMatch> findByBankAccount(String bankAccount);

}
