package com.ajadhav.finsight.common.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ajadhav.finsight.IntegrationTest;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

class DatabaseTests extends IntegrationTest {

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void migrationCreatesAllTablesAsStrict() {
		assertThat(jdbc.queryForList("SELECT name FROM pragma_table_list WHERE strict = 1", String.class))
				.containsExactlyInAnyOrder("app_user", "account", "category", "txn", "budget", "savings_goal",
						"goal_contribution", "import_profile", "gpay_account_match");
	}

	@Test
	void connectionPragmasAreActive() {
		assertThat(jdbc.queryForObject("PRAGMA foreign_keys", Integer.class)).isEqualTo(1);
		assertThat(jdbc.queryForObject("PRAGMA journal_mode", String.class)).isEqualTo("wal");
		assertThat(jdbc.queryForObject("PRAGMA busy_timeout", Integer.class)).isEqualTo(5000);
	}

	@Test
	void foreignKeysAreEnforced() {
		assertThatThrownBy(
				() -> jdbc.update("INSERT INTO budget (category_id, effective_from) VALUES (999, '2026-12')"))
				.isInstanceOf(DataAccessException.class)
				.hasMessageContaining("FOREIGN KEY");
	}

	@Test
	void sqlDefaultTimestampsRoundTripThroughTheConverter() {
		String stored = jdbc.queryForObject("SELECT strftime('%Y-%m-%dT%H:%M:%fZ', 'now')", String.class);
		InstantConverter converter = new InstantConverter();
		assertThat(converter.convertToDatabaseColumn(converter.convertToEntityAttribute(stored))).isEqualTo(stored);
	}

	@Test
	void timestampsAlwaysHaveThreeFractionDigits() {
		InstantConverter converter = new InstantConverter();
		assertThat(converter.convertToDatabaseColumn(Instant.parse("2026-12-26T10:15:30Z")))
				.isEqualTo("2026-12-26T10:15:30.000Z");
		assertThat(converter.convertToDatabaseColumn(Instant.parse("2026-12-26T10:15:30.123456Z")))
				.isEqualTo("2026-12-26T10:15:30.123Z");
		assertThat(converter.convertToDatabaseColumn(null)).isNull();
		assertThat(converter.convertToEntityAttribute(null)).isNull();
	}

	@Test
	void datesAreStoredAsIsoText() {
		LocalDateConverter converter = new LocalDateConverter();
		assertThat(converter.convertToDatabaseColumn(LocalDate.of(2026, 4, 1))).isEqualTo("2026-04-01");
		assertThat(converter.convertToEntityAttribute("2026-04-01")).isEqualTo(LocalDate.of(2026, 4, 1));
		assertThat(converter.convertToDatabaseColumn(null)).isNull();
		assertThat(converter.convertToEntityAttribute(null)).isNull();
	}
}
