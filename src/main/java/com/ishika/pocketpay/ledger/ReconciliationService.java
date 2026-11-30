package com.ishika.pocketpay.ledger;

import com.ishika.pocketpay.common.Money;
import com.ishika.pocketpay.wallet.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Health check for money. Do cheezein verify karta hai:
 * 1. Poore ledger ka total = 0 (har debit ke saamne credit hai)
 * 2. Har wallet ka cached balance = uski ledger entries ka hisaab
 * Real fintech companies ye roz raat chalati hai. Mismatch aaya matlab kahi paisa "bana" ya "gayab" hua.
 */
@Service
public class ReconciliationService {

    private final LedgerEntryRepository ledgerEntryRepository;
    private final WalletRepository walletRepository;

    public ReconciliationService(LedgerEntryRepository ledgerEntryRepository, WalletRepository walletRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.walletRepository = walletRepository;
    }

    @Transactional(readOnly = true)
    public Report run() {
        Map<Long, Long> ledgerBalances = new HashMap<>();
        for (Object[] row : ledgerEntryRepository.netBalancePerWallet()) {
            ledgerBalances.put((Long) row[0], ((Number) row[1]).longValue());
        }

        List<Mismatch> mismatches = walletRepository.findAll().stream()
                .filter(w -> w.getBalancePaise() != ledgerBalances.getOrDefault(w.getId(), 0L))
                .map(w -> new Mismatch(w.getId(), Money.toRupees(w.getBalancePaise()),
                        Money.toRupees(ledgerBalances.getOrDefault(w.getId(), 0L))))
                .toList();

        long netTotal = ledgerEntryRepository.netTotal();
        return new Report(netTotal == 0 && mismatches.isEmpty(), Money.toRupees(netTotal),
                walletRepository.count(), mismatches);
    }

    public record Mismatch(Long walletId, BigDecimal cachedBalance, BigDecimal ledgerBalance) {
    }

    public record Report(boolean healthy, BigDecimal ledgerNetTotal, long walletsChecked, List<Mismatch> mismatches) {
    }
}
