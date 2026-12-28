package com.ajadhav.finsight.transaction.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A 409: a payment can only be imported once (GPAY-7). */
public class AlreadyImportedException extends ErrorResponseException {

	public AlreadyImportedException() {
		super(HttpStatus.CONFLICT);
		setDetail("Some of these payments are already imported. Nothing was saved. Upload the statement again.");
	}

}
