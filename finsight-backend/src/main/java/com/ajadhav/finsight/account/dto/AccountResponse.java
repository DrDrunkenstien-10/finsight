package com.ajadhav.finsight.account.dto;

import com.ajadhav.finsight.account.enums.AccountType;
import com.ajadhav.finsight.account.model.Account;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An account as shown to the user. Money is in paise.
 *
 * @param balance the current balance: the opening balance plus all transactions (ACC-2)
 * @param transactionCount includes transfers into the account
 */
public record AccountResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long id,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) AccountType type,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long openingBalance,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long balance,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean archived,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long transactionCount) {

	/** @param movement the sum of the account's transactions */
	public AccountResponse(Account account, long movement, long transactionCount) {
		this(account.getId(), account.getName(), account.getType(), account.getOpeningBalance(),
				account.getOpeningBalance() + movement, account.isArchived(), transactionCount);
	}

}
