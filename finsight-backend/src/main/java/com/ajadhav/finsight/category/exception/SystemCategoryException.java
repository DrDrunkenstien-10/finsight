package com.ajadhav.finsight.category.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A 409: the Uncategorised categories always exist (CAT-5). */
public class SystemCategoryException extends ErrorResponseException {

	public SystemCategoryException() {
		super(HttpStatus.CONFLICT);
		setDetail("Uncategorised can't be renamed or deleted");
	}

}
