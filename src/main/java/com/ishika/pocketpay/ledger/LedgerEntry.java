package com.ishika.pocketpay.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Double-entry ledger ki ek line. Ye table sirf INSERT hoti hai, kabhi UPDATE/DELETE nahi.
 * Har transaction ki exactly 2 entries: ek DEBIT (bhejne wala) aur ek CREDIT (lene wala), same amount.
 * Isliye poore ledger ka total hamesha 0 rehta hai. Agar 0 nahi hai to kahi bug hai.
 */
@Entity
@Table(name = "ledger_entries", indexes = {
        @Index(name = "idx_ledger_wallet", columnList = "wallet_id, id"),
        @Index(name = "idx_ledger_txn", columnList = "transaction_id")
})
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id", nullable = false, length = 40)
    private String transactionId;

    @Column(name = "wallet_id", nullable = false)
    private Long walletId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 6)
    private EntryDirection direction;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    // Is entry ke baad wallet me kitna bacha. Statement dikhane me kaam aata hai.
    @Column(name = "balance_after_paise", nullable = false)
    private long balanceAfterPaise;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LedgerEntry() {
    }

    public LedgerEntry(String transactionId, Long walletId, EntryDirection direction,
                       long amountPaise, long balanceAfterPaise, Instant createdAt) {
        this.transactionId = transactionId;
        this.walletId = walletId;
        this.direction = direction;
        this.amountPaise = amountPaise;
        this.balanceAfterPaise = balanceAfterPaise;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public Long getWalletId() {
        return walletId;
    }

    public EntryDirection getDirection() {
        return direction;
    }

    public long getAmountPaise() {
        return amountPaise;
    }

    public long getBalanceAfterPaise() {
        return balanceAfterPaise;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
