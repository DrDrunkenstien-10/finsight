package com.ajadhav.finsight.account.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A 404: no account has the requested ID. */
public class AccountNotFoundException extends ErrorResponseException {

	public AccountNotFoundException() {
		super(HttpStatus.NOT_FOUND);
		setDetail("This account no longer exists");
	}

}
