package com.ishika.pocketpay.controls;

import com.ishika.pocketpay.transaction.Category;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/** Parent ke lagaye hue rules jo teen ke har transfer pe check hote hai. */
@Entity
@Table(name = "spend_controls")
public class SpendControl {

    // Teen ki user id hi primary key hai (ek teen = ek control row)
    @Id
    @Column(name = "teen_user_id")
    private Long teenUserId;

    @Column(name = "daily_limit_paise", nullable = false)
    private long dailyLimitPaise;

    // null matlab per-transaction ki koi alag limit nahi
    @Column(name = "per_txn_limit_paise")
    private Long perTxnLimitPaise;

    // Freeze = parent ne wallet se kharch band kar diya (paisa aa sakta hai, ja nahi sakta)
    @Column(nullable = false)
    private boolean frozen;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "spend_control_blocked_categories", joinColumns = @JoinColumn(name = "teen_user_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 20)
    private Set<Category> blockedCategories = new HashSet<>();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected SpendControl() {
    }

    public SpendControl(Long teenUserId, long dailyLimitPaise) {
        this.teenUserId = teenUserId;
        this.dailyLimitPaise = dailyLimitPaise;
    }

    public void update(long dailyLimitPaise, Long perTxnLimitPaise, boolean frozen, Set<Category> blocked) {
        this.dailyLimitPaise = dailyLimitPaise;
        this.perTxnLimitPaise = perTxnLimitPaise;
        this.frozen = frozen;
        this.blockedCategories.clear();
        if (blocked != null) {
            this.blockedCategories.addAll(blocked);
        }
        this.updatedAt = Instant.now();
    }

    public Long getTeenUserId() {
        return teenUserId;
    }

    public long getDailyLimitPaise() {
        return dailyLimitPaise;
    }

    public Long getPerTxnLimitPaise() {
        return perTxnLimitPaise;
    }

    public boolean isFrozen() {
        return frozen;
    }

    public Set<Category> getBlockedCategories() {
        return blockedCategories.isEmpty() ? EnumSet.noneOf(Category.class) : EnumSet.copyOf(blockedCategories);
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
