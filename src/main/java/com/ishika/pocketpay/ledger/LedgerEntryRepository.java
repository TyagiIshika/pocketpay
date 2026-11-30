package com.ishika.pocketpay.ledger;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    Page<LedgerEntry> findByWalletIdOrderByIdDesc(Long walletId, Pageable pageable);

    List<LedgerEntry> findByTransactionId(String transactionId);

    /** Har wallet ka ledger se nikala hua balance: [walletId, credits - debits] */
    @Query("""
            select e.walletId,
                   sum(case when e.direction = com.ishika.pocketpay.ledger.EntryDirection.CREDIT
                            then e.amountPaise else -e.amountPaise end)
            from LedgerEntry e group by e.walletId
            """)
    List<Object[]> netBalancePerWallet();

    /** Poore ledger ka total. Double-entry sahi hai to ye hamesha 0 hoga. */
    @Query("""
            select coalesce(sum(case when e.direction = com.ishika.pocketpay.ledger.EntryDirection.CREDIT
                            then e.amountPaise else -e.amountPaise end), 0)
            from LedgerEntry e
            """)
    long netTotal();
}
