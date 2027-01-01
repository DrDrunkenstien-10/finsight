package com.ajadhav.finsight.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.ajadhav.finsight.auth.exception.TooManyAttemptsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class AttemptLimiterTests {

	private static final String IP = "203.0.113.7";

	private final MovableClock clock = new MovableClock();

	private final AttemptLimiter limiter = new AttemptLimiter(clock);

	@Test
	void sixthAttemptHasToWaitAMinute() {
		failFiveTimes();
		assertBlocked("60");
		clock.advance(Duration.ofSeconds(59).plusMillis(500));
		assertBlocked("1");
		clock.advance(Duration.ofMillis(500));
		assertAllowed();
		assertBlocked("60");
	}

	@Test
	void logsEachWaitOnlyOnce(CapturedOutput output) {
		failFiveTimes();
		assertThat(output).doesNotContain("Too many attempts");
		assertBlocked("60");
		assertBlocked("60");
		assertThat(output).containsOnlyOnce("Too many attempts from " + IP);
		clock.advance(Duration.ofMinutes(1));
		assertAllowed();
		assertBlocked("60");
		assertThat(output.toString().split("Too many attempts from ", -1)).hasSize(3);
	}

	@Test
	void rejectedAttemptsDoNotExtendTheWait() {
		failFiveTimes();
		clock.advance(Duration.ofSeconds(30));
		assertBlocked("30");
		clock.advance(Duration.ofSeconds(30));
		assertAllowed();
	}

	@Test
	void failuresExpireAfterFifteenMinutes() {
		failFiveTimes();
		clock.advance(Duration.ofMinutes(15));
		failFiveTimes();
		assertBlocked("60");
	}

	@Test
	void successClearsTheFailures() {
		failFiveTimes();
		limiter.clear(IP);
		assertAllowed();
	}

	@Test
	void clientsAreCountedSeparately() {
		failFiveTimes();
		assertThatCode(() -> limiter.acquire("203.0.113.8")).doesNotThrowAnyException();
	}

	@Test
	void parallelAttemptsCannotExceedTheLimit() {
		AtomicInteger allowed = new AtomicInteger();
		IntStream.range(0, 200).parallel().forEach(i -> {
			try {
				limiter.acquire(IP);
				allowed.incrementAndGet();
			}
			catch (TooManyAttemptsException ex) {
				// Expected for all but five.
			}
		});
		assertThat(allowed).hasValue(5);
	}

	private void failFiveTimes() {
		for (int i = 0; i < 5; i++) {
			limiter.acquire(IP);
		}
	}

	private void assertAllowed() {
		assertThatCode(() -> limiter.acquire(IP)).doesNotThrowAnyException();
	}

	private void assertBlocked(String retryAfter) {
		TooManyAttemptsException ex = catchThrowableOfType(TooManyAttemptsException.class, () -> limiter.acquire(IP));
		assertThat(ex).isNotNull();
		assertThat(ex.getHeaders().getFirst("Retry-After")).isEqualTo(retryAfter);
	}

	private static final class MovableClock extends Clock {

		private Instant now = Instant.parse("2026-12-26T10:00:00Z");

		void advance(Duration duration) {
			now = now.plus(duration);
		}

		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

	}

}
