package com.ajadhav.finsight.backup.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A 422: the file can't be restored. The existing data is unchanged (DATA-2). */
public class InvalidBackupException extends ErrorResponseException {

	/** @param message tells the user what is wrong with the file */
	public InvalidBackupException(String message) {
		super(HttpStatus.UNPROCESSABLE_CONTENT);
		setDetail(message);
	}

}
