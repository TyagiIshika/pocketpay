package com.ishika.pocketpay.transaction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

/**
 * Ek payment ka business record (kisne, kisko, kitna, kyun).
 * Paise ki actual movement ledger_entries me hoti hai (har txn ki 2 entries).
 *
 * Naam "PaymentTransaction" rakha kyunki "Transaction" naam JPA/Spring ke classes se clash karta hai.
 */
@Entity
@Table(name = "transactions",
        uniqueConstraints = @UniqueConstraint(name = "uk_txn_initiator_idem_key",
                columnNames = {"initiator_user_id", "idempotency_key"}),
        indexes = @Index(name = "idx_txn_from_wallet_created", columnList = "from_wallet_id, created_at"))
public class PaymentTransaction {

    @Id
    @Column(length = 40)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TxnType type;

    @Column(name = "from_wallet_id", nullable = false)
    private Long fromWalletId;

    @Column(name = "to_wallet_id", nullable = false)
    private Long toWalletId;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Category category;

    @Column(length = 140)
    private String note;

    @Column(name = "initiator_user_id", nullable = false)
    private Long initiatorUserId;

    /*
     * Client har transfer ke saath ek unique key bhejta hai.
     * Same user + same key = same request, chahe network retry ho ya button 2 baar dabe.
     * DB level pe unique constraint hai, to 2 parallel request aaye tab bhi ek hi bachegi.
     */
    @Column(name = "idempotency_key", nullable = false, length = 64)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PaymentTransaction() {
    }

    public PaymentTransaction(TxnType type, Long fromWalletId, Long toWalletId, long amountPaise,
                              Category category, String note, Long initiatorUserId,
                              String idempotencyKey, Instant createdAt) {
        this.id = "txn_" + UUID.randomUUID().toString().replace("-", "");
        this.type = type;
        this.fromWalletId = fromWalletId;
        this.toWalletId = toWalletId;
        this.amountPaise = amountPaise;
        this.category = category;
        this.note = note;
        this.initiatorUserId = initiatorUserId;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public TxnType getType() {
        return type;
    }

    public Long getFromWalletId() {
        return fromWalletId;
    }

    public Long getToWalletId() {
        return toWalletId;
    }

    public long getAmountPaise() {
        return amountPaise;
    }

    public Category getCategory() {
        return category;
    }

    public String getNote() {
        return note;
    }

    public Long getInitiatorUserId() {
        return initiatorUserId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
