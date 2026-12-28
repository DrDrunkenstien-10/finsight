package com.ajadhav.finsight.category.repository;

import com.ajadhav.finsight.category.enums.CategoryKind;
import com.ajadhav.finsight.category.model.Category;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Names are compared ignoring case, because the column is {@code COLLATE NOCASE}. */
public interface CategoryRepository extends JpaRepository<Category, Long> {

	/** By name, with the Uncategorised categories last. */
	List<Category> findAllByOrderBySystemAscNameAsc();

	boolean existsByNameAndKind(String name, CategoryKind kind);

	boolean existsByNameAndKindAndIdNot(String name, CategoryKind kind, Long id);

	/** Leaves out categories without transactions. */
	@Query(nativeQuery = true, value = """
			SELECT category_id AS categoryId, count(*) AS total
			FROM txn
			WHERE category_id IS NOT NULL
			GROUP BY category_id""")
	List<TransactionCount> countTransactionsByCategory();

	@Query(nativeQuery = true, value = "SELECT count(*) FROM txn WHERE category_id = :id")
	long countTransactions(Long id);

	/** Gives every transaction of one category to another. */
	@Modifying
	@Query(nativeQuery = true, value = """
			UPDATE txn
			SET category_id = :toId, updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')
			WHERE category_id = :fromId""")
	void moveTransactions(Long fromId, Long toId);

	/** One row of {@link #countTransactionsByCategory()}. */
	interface TransactionCount {

		Long getCategoryId();

		Long getTotal();

	}

}
