package com.ajadhav.finsight.category.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A 404: no category has the requested ID. */
public class CategoryNotFoundException extends ErrorResponseException {

	public CategoryNotFoundException() {
		super(HttpStatus.NOT_FOUND);
		setDetail("This category no longer exists");
	}

}
