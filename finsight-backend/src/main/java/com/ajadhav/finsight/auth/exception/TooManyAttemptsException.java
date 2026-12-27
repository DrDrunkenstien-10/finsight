package com.ajadhav.finsight.auth.exception;

import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A 429 that tells the client how long to wait. */
public class TooManyAttemptsException extends ErrorResponseException {

	private final long retryAfterSeconds;

	public TooManyAttemptsException(Duration wait) {
		super(HttpStatus.TOO_MANY_REQUESTS);
		// Rounded up, so that a client waiting this long is not turned away again.
		this.retryAfterSeconds = wait.plusMillis(999).toSeconds();
		setDetail("Too many attempts. Try again in " + retryAfterSeconds + " seconds.");
	}

	@Override
	public HttpHeaders getHeaders() {
		HttpHeaders headers = new HttpHeaders();
		headers.set(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
		return headers;
	}

}
