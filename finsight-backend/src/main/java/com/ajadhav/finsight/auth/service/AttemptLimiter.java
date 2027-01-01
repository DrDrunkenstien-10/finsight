package com.ajadhav.finsight.auth.service;

import com.ajadhav.finsight.auth.exception.TooManyAttemptsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Slows down password guessing per client IP (AUTH-8). After 5 failures in 15 minutes, one attempt per minute is
 * allowed, so nobody is ever locked out permanently.
 */
@Service
public class AttemptLimiter {

	private static final Logger log = LoggerFactory.getLogger(AttemptLimiter.class);

	private static final int FREE_ATTEMPTS = 5;

	private static final Duration WINDOW = Duration.ofMinutes(15);

	private static final Duration DELAY = Duration.ofMinutes(1);

	private final Clock clock;

	private final Map<String, Deque<Instant>> attemptsByIp = new HashMap<>();

	/** Clients whose current wait is already in the log, so that they can't flood it. */
	private final Set<String> loggedIps = new HashSet<>();

	public AttemptLimiter(Clock clock) {
		this.clock = clock;
	}

	/**
	 * Records an attempt. Call it before checking the password, so that parallel requests can't all get in before the
	 * first failure is counted.
	 * @throws TooManyAttemptsException if the client has to wait first
	 */
	public synchronized void acquire(String ip) {
		Instant now = clock.instant();
		Instant windowStart = now.minus(WINDOW);
		attemptsByIp.values().forEach(attempts -> attempts.removeIf(attempt -> !attempt.isAfter(windowStart)));
		attemptsByIp.values().removeIf(Deque::isEmpty);
		loggedIps.retainAll(attemptsByIp.keySet());

		Deque<Instant> attempts = attemptsByIp.computeIfAbsent(ip, key -> new ArrayDeque<>());
		if (attempts.size() >= FREE_ATTEMPTS) {
			Instant next = attempts.getLast().plus(DELAY);
			if (now.isBefore(next)) {
				if (loggedIps.add(ip)) {
					log.warn("Too many attempts from {}", ip);
				}
				throw new TooManyAttemptsException(Duration.between(now, next));
			}
		}
		attempts.addLast(now);
		loggedIps.remove(ip);
	}

	/** Forgets the client's failures after a successful attempt. */
	public synchronized void clear(String ip) {
		attemptsByIp.remove(ip);
		loggedIps.remove(ip);
	}

}
