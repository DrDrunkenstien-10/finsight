package com.ajadhav.finsight.common.exception;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A 400 for a single field that only business logic can check, shaped like a validation failure. */
public class InvalidFieldException extends ErrorResponseException {

	public InvalidFieldException(String field, String message) {
		super(HttpStatus.BAD_REQUEST);
		setDetail("Validation failed");
		getBody().setProperty("errors", List.of(new FieldError(field, message)));
	}

}
