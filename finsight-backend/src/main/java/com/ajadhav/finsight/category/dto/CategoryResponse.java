package com.ajadhav.finsight.category.dto;

import com.ajadhav.finsight.category.enums.CategoryKind;
import com.ajadhav.finsight.category.model.Category;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A category as shown to the user.
 *
 * @param system whether this is the Uncategorised category, which can't be renamed or deleted
 */
public record CategoryResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) CategoryKind kind,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean system,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long transactionCount) {

	public CategoryResponse(Category category, long transactionCount) {
		this(category.getId(), category.getName(), category.getKind(), category.isSystem(), transactionCount);
	}

}
