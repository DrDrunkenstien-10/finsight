package com.ajadhav.finsight.transaction.dto;

import com.ajadhav.finsight.transaction.enums.TransactionType;

/**
 * The sum of a category's transactions in a period.
 *
 * @param type the only type of transaction that the category can have
 * @param amount in paise
 */
public record CategoryTotal(long categoryId, String name, TransactionType type, long amount) {
}
