package com.ajadhav.finsight.gpay.dto;

import com.ajadhav.finsight.transaction.dto.ImportedTransaction;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * The reviewed rows of a statement.
 *
 * @param matches the account of each bank account, to remember for the next import
 */
public record GpayImportRequest(@NotNull @Size(max = 100) List<@NotNull @Valid Match> matches,
		@NotEmpty @Size(max = 5000) List<@NotNull @Valid ImportedTransaction> transactions) {

	/** Which account a bank account belongs to. */
	public record Match(@NotBlank @Size(max = 200) String bankAccount, @NotNull Long accountId) {
	}

}
