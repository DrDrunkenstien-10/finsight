package com.ajadhav.finsight.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RenameCategoryRequest(@NotBlank @Size(max = 100) String name) {

	/** Phone keyboards often add a space after a completed word. */
	public RenameCategoryRequest {
		name = name == null ? null : name.strip();
	}

}
