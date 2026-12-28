package com.ajadhav.finsight.transaction.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A 404: no transaction has the requested ID. */
public class TransactionNotFoundException extends ErrorResponseException {

	public TransactionNotFoundException() {
		super(HttpStatus.NOT_FOUND);
		setDetail("This transaction no longer exists");
	}

}
