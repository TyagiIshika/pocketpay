package com.ishika.pocketpay.wallet;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface WalletRepository extends JpaRepository<Wallet, Long> {

    Optional<Wallet> findByUserId(Long userId);

    Optional<Wallet> findFirstByType(WalletType type);

    /*
     * SELECT ... FOR UPDATE. Jab tak meri transaction khatam nahi hoti,
     * koi doosri transaction is wallet row ko lock nahi kar sakti. Isse double-spend ruk jata hai.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Wallet w where w.id = :id")
    Optional<Wallet> lockById(@Param("id") Long id);
}
