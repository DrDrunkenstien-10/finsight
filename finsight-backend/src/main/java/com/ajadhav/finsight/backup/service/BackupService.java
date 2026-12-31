package com.ajadhav.finsight.backup.service;

import com.ajadhav.finsight.backup.dto.Backup;
import com.ajadhav.finsight.backup.dto.Backup.BackupCategory;
import com.ajadhav.finsight.backup.dto.Backup.BackupTransaction;
import com.ajadhav.finsight.backup.exception.InvalidBackupException;
import com.ajadhav.finsight.backup.repository.BackupRepository;
import com.ajadhav.finsight.category.enums.CategoryKind;
import com.ajadhav.finsight.transaction.enums.TransactionType;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.sql.SQLException;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Creates backups of all the user's data, and restores them. */
@Service
public class BackupService {

	private static final Logger log = LoggerFactory.getLogger(BackupService.class);

	/** SQLITE_CONSTRAINT, which covers every kind of constraint. */
	private static final int CONSTRAINT_ERROR = 19;

	private final BackupRepository repository;

	private final JsonMapper json;

	private final Validator validator;

	private final TransactionTemplate transaction;

	private final Clock clock;

	public BackupService(BackupRepository repository, JsonMapper json, Validator validator,
			TransactionTemplate transaction, Clock clock) {
		this.repository = repository;
		this.json = json;
		this.validator = validator;
		this.transaction = transaction;
		this.clock = clock;
	}

	/** Everything as of one moment (DATA-1). */
	@Transactional(readOnly = true)
	public Backup create() {
		return new Backup(Backup.FORMAT_VERSION, clock.instant(), repository.findAccounts(),
				repository.findCategories(), repository.findTransactions(), repository.findGpayAccountMatches());
	}

	/**
	 * Replaces all data with a backup, or changes nothing if that fails (DATA-2). Not transactional as a whole, because
	 * reading the file would block the only database connection.
	 * @throws InvalidBackupException if the file can't be used
	 */
	public void restore(byte[] file) {
		Backup backup = read(file);
		checkCategories(backup);
		try {
			transaction.executeWithoutResult(status -> repository.replaceAll(backup));
		}
		catch (DataAccessException ex) {
			if (ex.getMostSpecificCause() instanceof SQLException cause && cause.getErrorCode() == CONSTRAINT_ERROR) {
				throw new InvalidBackupException(
						"This backup is damaged: some of its entries are duplicated or don't belong together");
			}
			throw ex;
		}
		log.info("Backup restored");
	}

	private Backup read(byte[] file) {
		checkVersion(file);
		Backup backup;
		try {
			backup = json.readValue(file, Backup.class);
		}
		catch (JacksonException ex) {
			throw new InvalidBackupException("This backup is damaged: some of its values can't be read");
		}
		validator.validate(backup).stream().findFirst().ifPresent(BackupService::refuse);
		return backup;
	}

	/** Reads nothing but the version, because the rest of a newer format may not be readable. */
	private void checkVersion(byte[] file) {
		Integer version;
		try {
			Header header = json.readValue(file, Header.class);
			version = header == null ? null : header.formatVersion();
		}
		catch (JacksonException ex) {
			version = null;
		}
		if (version == null || version < 1) {
			throw new InvalidBackupException("This file isn't a Finsight backup");
		}
		if (version > Backup.FORMAT_VERSION) {
			throw new InvalidBackupException(
					"This backup was made by a newer version of Finsight. Update the app first.");
		}
	}

	/** Names the place of the problem, but not the value, which is financial data. */
	private static void refuse(ConstraintViolation<Backup> violation) {
		throw new InvalidBackupException("This backup is damaged: %s %s".formatted(violation.getPropertyPath(),
				violation.getMessage()));
	}

	/** Checks the rules that the database can't (SCHEMA.md §3.3, §3.4). */
	private static void checkCategories(Backup backup) {
		for (CategoryKind kind : CategoryKind.values()) {
			if (backup.categories().stream().noneMatch(category -> category.system() && category.kind() == kind)) {
				throw new InvalidBackupException("This backup is damaged: an Uncategorised category is missing");
			}
		}
		Map<Long, CategoryKind> kinds = new HashMap<>();
		for (BackupCategory category : backup.categories()) {
			kinds.put(category.id(), category.kind());
		}
		List<BackupTransaction> transactions = backup.transactions();
		for (int i = 0; i < transactions.size(); i++) {
			BackupTransaction txn = transactions.get(i);
			CategoryKind kind = kinds.get(txn.categoryId());
			// The database refuses unknown categories, and transfers with a category.
			if (kind != null && txn.type() != TransactionType.TRANSFER && !kind.name().equals(txn.type().name())) {
				throw new InvalidBackupException(
						"This backup is damaged: transactions[%d] has a category of the wrong kind".formatted(i));
			}
		}
	}

	private record Header(Integer formatVersion) {
	}

}
