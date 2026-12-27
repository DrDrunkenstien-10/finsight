package com.ajadhav.finsight.auth.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A 409: the single user of this install already exists. */
public class SetupAlreadyCompleteException extends ErrorResponseException {

	public SetupAlreadyCompleteException() {
		super(HttpStatus.CONFLICT);
		setDetail("Setup is already complete");
	}

}
