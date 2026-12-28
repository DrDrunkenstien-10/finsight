package com.ajadhav.finsight.transaction.dto;

import com.ajadhav.finsight.transaction.enums.TransactionType;
import java.time.LocalDate;

/**
 * What two records of the same payment have in common (GPAY-8).
 *
 * @param accountId the source account of a transfer, otherwise the only account
 * @param amount in paise
 */
public record TransactionKey(Long accountId, LocalDate date, long amount, TransactionType type) {
}
