package com.ajadhav.finsight.gpay.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A 422: the uploaded file can't be read as a Google Pay statement (GPAY-11). */
public class InvalidStatementException extends ErrorResponseException {

	/** @param message tells the user what is wrong with the file */
	public InvalidStatementException(String message) {
		super(HttpStatus.UNPROCESSABLE_CONTENT);
		setDetail(message);
	}

}
