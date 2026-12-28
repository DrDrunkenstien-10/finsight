package com.ajadhav.finsight.category.dto;

import com.ajadhav.finsight.category.enums.CategoryKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateCategoryRequest(@NotBlank @Size(max = 100) String name, @NotNull CategoryKind kind) {

	/** Phone keyboards often add a space after a completed word. */
	public CreateCategoryRequest {
		name = name == null ? null : name.strip();
	}

}
