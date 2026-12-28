package com.ajadhav.finsight.category.controller;

import com.ajadhav.finsight.category.dto.CategoryResponse;
import com.ajadhav.finsight.category.dto.CreateCategoryRequest;
import com.ajadhav.finsight.category.dto.RenameCategoryRequest;
import com.ajadhav.finsight.category.service.CategoryService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lists, adds, renames and deletes categories. */
@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

	private final CategoryService categories;

	public CategoryController(CategoryService categories) {
		this.categories = categories;
	}

	/** Both kinds in one list, by name with Uncategorised last. */
	@GetMapping
	public List<CategoryResponse> list() {
		return categories.list();
	}

	/** Adds a category. */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public CategoryResponse create(@Valid @RequestBody CreateCategoryRequest body) {
		return categories.create(body);
	}

	/** Renames a category. The kind can't be changed. */
	@PutMapping("/{id}")
	public CategoryResponse rename(@PathVariable long id, @Valid @RequestBody RenameCategoryRequest body) {
		return categories.rename(id, body);
	}

	/** Deletes a category. If it has transactions, {@code moveTo} names the category that gets them. */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable long id, @RequestParam(required = false) Long moveTo) {
		categories.delete(id, moveTo);
	}

}
