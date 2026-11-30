package com.ishika.pocketpay.topup;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Wallet top-up ka order. Flow:
 * 1. User order banata hai (status CREATED)
 * 2. User gateway pe pay karta hai
 * 3. Gateway hamare webhook ko batata hai SUCCESS/FAILED, tab wallet credit hota hai
 * Wallet kabhi bhi client ke bolne pe credit nahi hota, sirf verified webhook pe.
 */
@Entity
@Table(name = "topup_orders")
public class TopupOrder {

    @Id
    @Column(length = 40)
    private String id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TopupStatus status = TopupStatus.CREATED;

    @Column(name = "gateway_ref", length = 64)
    private String gatewayRef;

    @Column(name = "transaction_id", length = 40)
    private String transactionId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected TopupOrder() {
    }

    public TopupOrder(Long userId, long amountPaise) {
        this.id = "ord_" + UUID.randomUUID().toString().replace("-", "");
        this.userId = userId;
        this.amountPaise = amountPaise;
    }

    public void markPaid(String gatewayRef, String transactionId) {
        this.status = TopupStatus.PAID;
        this.gatewayRef = gatewayRef;
        this.transactionId = transactionId;
        this.updatedAt = Instant.now();
    }

    public void markFailed(String gatewayRef) {
        this.status = TopupStatus.FAILED;
        this.gatewayRef = gatewayRef;
        this.updatedAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public long getAmountPaise() {
        return amountPaise;
    }

    public TopupStatus getStatus() {
        return status;
    }

    public String getGatewayRef() {
        return gatewayRef;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
