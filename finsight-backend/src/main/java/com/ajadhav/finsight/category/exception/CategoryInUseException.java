package com.ajadhav.finsight.category.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A 409: the category's transactions have to be moved before it can be deleted (CAT-4). */
public class CategoryInUseException extends ErrorResponseException {

	public CategoryInUseException() {
		super(HttpStatus.CONFLICT);
		setDetail("This category has transactions. Choose a category to move them to.");
	}

}
