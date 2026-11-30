package com.ishika.pocketpay.wallet;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "wallets")
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Ek user ka ek hi wallet. SYSTEM wallet ka user_id null hota hai.
    @Column(name = "user_id", unique = true)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WalletType type;

    /*
     * Ye balance sirf ek "cache" hai jaldi padhne ke liye.
     * Asli source of truth ledger_entries table hai. ReconciliationService check karta hai
     * ki dono hamesha match kare.
     */
    @Column(name = "balance_paise", nullable = false)
    private long balancePaise;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    // Extra safety: koi bina lock ke update kare to optimistic lock exception aa jaye
    @Version
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Wallet() {
    }

    public Wallet(Long userId, WalletType type) {
        this.userId = userId;
        this.type = type;
    }

    public void credit(long amountPaise) {
        this.balancePaise += amountPaise;
    }

    public void debit(long amountPaise) {
        this.balancePaise -= amountPaise;
    }

    public boolean isSystem() {
        return type != WalletType.USER;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public WalletType getType() {
        return type;
    }

    public long getBalancePaise() {
        return balancePaise;
    }

    public String getCurrency() {
        return currency;
    }
}
