package com.ajadhav.finsight.transaction.dto;

import com.ajadhav.finsight.account.model.Account;
import com.ajadhav.finsight.category.model.Category;
import com.ajadhav.finsight.transaction.enums.TransactionType;
import com.ajadhav.finsight.transaction.model.Transaction;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/**
 * A transaction as shown to the user.
 *
 * @param amount in paise, always positive
 * @param account the source account of a transfer, otherwise the only account
 * @param toAccount the destination of a transfer, otherwise null
 * @param category null for transfers
 */
public record TransactionResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) TransactionType type,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate date,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long amount,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) NamedReference account, NamedReference toAccount,
		NamedReference category,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = { "string", "null" }) String description,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = { "string", "null" }) String note,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean imported) {

	public TransactionResponse(Transaction transaction) {
		this(transaction.getId(), transaction.getType(), transaction.getDate(), transaction.getAmount(),
				reference(transaction.getAccount()), reference(transaction.getToAccount()),
				reference(transaction.getCategory()), transaction.getDescription(), transaction.getNote(),
				transaction.isImported());
	}

	private static NamedReference reference(Account account) {
		return account == null ? null : new NamedReference(account.getId(), account.getName());
	}

	private static NamedReference reference(Category category) {
		return category == null ? null : new NamedReference(category.getId(), category.getName());
	}

	/** An account or category, with just enough to show it. */
	public record NamedReference(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name) {
	}

}
