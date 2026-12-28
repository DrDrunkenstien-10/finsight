package com.ajadhav.finsight.gpay.dto;

import com.ajadhav.finsight.transaction.enums.TransactionType;
import java.time.LocalDate;
import java.util.List;

/**
 * What was read from a statement.
 *
 * @param sent the total that the statement names, in paise, or null if there is none
 * @param received likewise
 */
public record Statement(Long sent, Long received, List<Payment> payments, List<UnreadableRow> unreadable) {

	/**
	 * One payment.
	 *
	 * @param amount in paise
	 * @param bankAccount the user's bank account, such as "State Bank of India 1234"
	 * @param toBankAccount the destination of a self transfer, if the statement names it
	 */
	public record Payment(LocalDate date, TransactionType type, String description, long amount,
			String upiTransactionId, String bankAccount, String toBankAccount) {
	}

}
