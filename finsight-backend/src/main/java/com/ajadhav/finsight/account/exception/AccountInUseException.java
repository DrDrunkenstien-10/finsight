package com.ajadhav.finsight.account.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A 409: an account with transactions can only be archived (ACC-5). */
public class AccountInUseException extends ErrorResponseException {

	public AccountInUseException() {
		super(HttpStatus.CONFLICT);
		setDetail("This account has transactions. Archive it instead.");
	}

}
