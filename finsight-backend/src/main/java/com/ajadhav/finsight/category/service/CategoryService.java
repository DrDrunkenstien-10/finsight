package com.ajadhav.finsight.category.service;

import com.ajadhav.finsight.category.dto.CategoryResponse;
import com.ajadhav.finsight.category.dto.CreateCategoryRequest;
import com.ajadhav.finsight.category.dto.RenameCategoryRequest;
import com.ajadhav.finsight.category.exception.CategoryInUseException;
import com.ajadhav.finsight.category.exception.CategoryNotFoundException;
import com.ajadhav.finsight.category.exception.SystemCategoryException;
import com.ajadhav.finsight.category.model.Category;
import com.ajadhav.finsight.category.repository.CategoryRepository;
import com.ajadhav.finsight.category.repository.CategoryRepository.TransactionCount;
import com.ajadhav.finsight.common.exception.InvalidFieldException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages the categories. Each transaction holds the only database connection, so nothing can change between a check
 * and the write that follows it.
 */
@Service
public class CategoryService {

	private final CategoryRepository categories;

	public CategoryService(CategoryRepository categories) {
		this.categories = categories;
	}

	/** Every category by name, with Uncategorised last. */
	@Transactional(readOnly = true)
	public List<CategoryResponse> list() {
		Map<Long, Long> counts = categories.countTransactionsByCategory()
			.stream()
			.collect(Collectors.toMap(TransactionCount::getCategoryId, TransactionCount::getTotal));
		return categories.findAllByOrderBySystemAscNameAsc()
			.stream()
			.map(category -> new CategoryResponse(category, counts.getOrDefault(category.getId(), 0L)))
			.toList();
	}

	/** Adds a category. Its name must be new within its kind (CAT-6). */
	@Transactional
	public CategoryResponse create(CreateCategoryRequest request) {
		if (categories.existsByNameAndKind(request.name(), request.kind())) {
			throw nameTaken();
		}
		return new CategoryResponse(categories.save(new Category(request.name(), request.kind())), 0);
	}

	/** Renames a category, unless it is Uncategorised. */
	@Transactional
	public CategoryResponse rename(long id, RenameCategoryRequest request) {
		Category category = findEditable(id);
		if (categories.existsByNameAndKindAndIdNot(request.name(), category.getKind(), id)) {
			throw nameTaken();
		}
		category.setName(request.name());
		return new CategoryResponse(category, categories.countTransactions(id));
	}

	/**
	 * Deletes a category and its budgets, after moving its transactions (CAT-4).
	 * @param moveTo the category that gets the transactions; may be null if there are none
	 */
	@Transactional
	public void delete(long id, Long moveTo) {
		Category category = findEditable(id);
		if (moveTo != null) {
			checkTarget(category, moveTo);
			categories.moveTransactions(id, moveTo);
		}
		else if (categories.countTransactions(id) > 0) {
			throw new CategoryInUseException();
		}
		categories.delete(category);
	}

	private Category findEditable(long id) {
		Category category = categories.findById(id).orElseThrow(CategoryNotFoundException::new);
		if (category.isSystem()) {
			throw new SystemCategoryException();
		}
		return category;
	}

	private void checkTarget(Category category, Long moveTo) {
		if (moveTo.equals(category.getId())) {
			throw new InvalidFieldException("moveTo", "must be a different category");
		}
		Category target = categories.findById(moveTo)
			.orElseThrow(() -> new InvalidFieldException("moveTo", "no longer exists"));
		if (target.getKind() != category.getKind()) {
			throw new InvalidFieldException("moveTo", "must be of the same kind");
		}
	}

	private static InvalidFieldException nameTaken() {
		return new InvalidFieldException("name", "is already used");
	}

}
