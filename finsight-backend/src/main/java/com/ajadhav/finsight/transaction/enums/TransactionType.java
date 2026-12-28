package com.ajadhav.finsight.transaction.enums;

/** The direction of a transaction. Its amount is always positive. */
public enum TransactionType {

	INCOME, EXPENSE,

	/** Moves money between two accounts, and counts as neither income nor spending. */
	TRANSFER

}
