package com.ajadhav.finsight.backup.repository;

import com.ajadhav.finsight.account.enums.AccountType;
import com.ajadhav.finsight.backup.dto.Backup;
import com.ajadhav.finsight.backup.dto.Backup.BackupAccount;
import com.ajadhav.finsight.backup.dto.Backup.BackupAccountMatch;
import com.ajadhav.finsight.backup.dto.Backup.BackupCategory;
import com.ajadhav.finsight.backup.dto.Backup.BackupTransaction;
import com.ajadhav.finsight.category.enums.CategoryKind;
import com.ajadhav.finsight.common.persistence.InstantConverter;
import com.ajadhav.finsight.transaction.enums.TransactionType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reads and replaces whole tables. Uses SQL, because the entities can't be saved with an ID and timestamps of our
 * choice. The caller provides the transaction.
 */
@Repository
public class BackupRepository {

	private static final InstantConverter INSTANTS = new InstantConverter();

	private final JdbcTemplate jdbc;

	public BackupRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public List<BackupAccount> findAccounts() {
		return jdbc.query("SELECT * FROM account ORDER BY id",
				(row, i) -> new BackupAccount(row.getLong("id"), row.getString("name"),
						AccountType.valueOf(row.getString("type")), row.getLong("opening_balance"),
						row.getBoolean("archived"), instant(row, "created_at"), instant(row, "updated_at")));
	}

	public List<BackupCategory> findCategories() {
		return jdbc.query("SELECT * FROM category ORDER BY id",
				(row, i) -> new BackupCategory(row.getLong("id"), row.getString("name"),
						CategoryKind.valueOf(row.getString("kind")), row.getBoolean("is_system"),
						instant(row, "created_at"), instant(row, "updated_at")));
	}

	public List<BackupTransaction> findTransactions() {
		return jdbc.query("SELECT * FROM txn ORDER BY id",
				(row, i) -> new BackupTransaction(row.getLong("id"), TransactionType.valueOf(row.getString("type")),
						LocalDate.parse(row.getString("txn_date")), row.getLong("amount"), row.getLong("account_id"),
						nullableLong(row, "to_account_id"), nullableLong(row, "category_id"),
						row.getString("description"), row.getString("note"), row.getBoolean("imported"),
						row.getString("upi_transaction_id"), instant(row, "created_at"), instant(row, "updated_at")));
	}

	public List<BackupAccountMatch> findGpayAccountMatches() {
		return jdbc.query("SELECT * FROM gpay_account_match ORDER BY id",
				(row, i) -> new BackupAccountMatch(row.getString("bank_account"), row.getLong("account_id"),
						instant(row, "created_at"), instant(row, "updated_at")));
	}

	/** Deletes everything that a backup covers, and then adds the contents of this one. */
	public void replaceAll(Backup backup) {
		// Rows that refer to others go first, and are added last.
		jdbc.update("DELETE FROM gpay_account_match");
		jdbc.update("DELETE FROM txn");
		jdbc.update("DELETE FROM account");
		jdbc.update("DELETE FROM category");

		insert("""
				INSERT INTO account (id, name, type, opening_balance, archived, created_at, updated_at)
				VALUES (?, ?, ?, ?, ?, ?, ?)""", backup.accounts(),
				account -> new Object[] { account.id(), account.name(), account.type().name(), account.openingBalance(),
						account.archived(), text(account.createdAt()), text(account.updatedAt()) });
		insert("""
				INSERT INTO category (id, name, kind, is_system, created_at, updated_at)
				VALUES (?, ?, ?, ?, ?, ?)""", backup.categories(),
				category -> new Object[] { category.id(), category.name(), category.kind().name(), category.system(),
						text(category.createdAt()), text(category.updatedAt()) });
		insert("""
				INSERT INTO txn (id, type, txn_date, amount, account_id, to_account_id, category_id, description, note,
				                 imported, upi_transaction_id, created_at, updated_at)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""", backup.transactions(),
				txn -> new Object[] { txn.id(), txn.type().name(), txn.date().toString(), txn.amount(), txn.accountId(),
						txn.toAccountId(), txn.categoryId(), txn.description(), txn.note(), txn.imported(),
						txn.upiTransactionId(), text(txn.createdAt()), text(txn.updatedAt()) });
		insert("""
				INSERT INTO gpay_account_match (bank_account, account_id, created_at, updated_at)
				VALUES (?, ?, ?, ?)""", backup.gpayAccountMatches(),
				match -> new Object[] { match.bankAccount(), match.accountId(), text(match.createdAt()),
						text(match.updatedAt()) });
	}

	private <T> void insert(String sql, List<T> rows, Function<T, Object[]> toValues) {
		jdbc.batchUpdate(sql, rows.stream().map(toValues).toList());
	}

	private static Long nullableLong(ResultSet row, String column) throws SQLException {
		long value = row.getLong(column);
		return row.wasNull() ? null : value;
	}

	private static Instant instant(ResultSet row, String column) throws SQLException {
		return INSTANTS.convertToEntityAttribute(row.getString(column));
	}

	private static String text(Instant instant) {
		return INSTANTS.convertToDatabaseColumn(instant);
	}

}
