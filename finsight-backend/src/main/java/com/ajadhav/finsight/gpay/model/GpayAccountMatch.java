package com.ajadhav.finsight.gpay.model;

import com.ajadhav.finsight.account.model.Account;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** Remembers which account a bank account in Google Pay statements belongs to (GPAY-3). */
@Entity
public class GpayAccountMatch {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String bankAccount;

	@ManyToOne(fetch = FetchType.LAZY)
	private Account account;

	@CreationTimestamp
	private Instant createdAt;

	@UpdateTimestamp
	private Instant updatedAt;

	protected GpayAccountMatch() {
	}

	public GpayAccountMatch(String bankAccount) {
		this.bankAccount = bankAccount;
	}

	/** The bank's name and the last four digits, as written in the statement. */
	public String getBankAccount() {
		return bankAccount;
	}

	public Account getAccount() {
		return account;
	}

	public void setAccount(Account account) {
		this.account = account;
	}

}
