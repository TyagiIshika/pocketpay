package com.ishika.pocketpay.transaction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, String> {

    Optional<PaymentTransaction> findByInitiatorUserIdAndIdempotencyKey(Long initiatorUserId, String idempotencyKey);

    // Aaj kitna kharch hua (daily limit check ke liye). Sirf TRANSFER count hote hai, top-up nahi.
    @Query("""
            select coalesce(sum(t.amountPaise), 0) from PaymentTransaction t
            where t.fromWalletId = :walletId
              and t.type = com.ishika.pocketpay.transaction.TxnType.TRANSFER
              and t.createdAt >= :since
            """)
    long sumOutgoingTransfersSince(@Param("walletId") Long walletId, @Param("since") Instant since);
}
