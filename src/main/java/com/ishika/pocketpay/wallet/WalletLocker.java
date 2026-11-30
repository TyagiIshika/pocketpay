package com.ishika.pocketpay.wallet;

import com.ishika.pocketpay.common.BusinessException;
import com.ishika.pocketpay.common.ErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Do wallets ko lock karna.
 *
 * Deadlock wali problem: A->B transfer pehle A lock kare aur B->A transfer pehle B lock kare,
 * to dono ek doosre ka wait karte reh jayenge. Isliye hamesha CHHOTI id wala wallet pehle lock karte hai.
 * Sab ek hi order me lock lenge to circular wait ban hi nahi sakta.
 */
@Component
public class WalletLocker {

    private final WalletRepository walletRepository;

    public WalletLocker(WalletRepository walletRepository) {
        this.walletRepository = walletRepository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public LockedPair lockBoth(Long fromWalletId, Long toWalletId) {
        Long first = Math.min(fromWalletId, toWalletId);
        Long second = Math.max(fromWalletId, toWalletId);
        Wallet a = lock(first);
        Wallet b = lock(second);
        return fromWalletId.equals(first) ? new LockedPair(a, b) : new LockedPair(b, a);
    }

    private Wallet lock(Long id) {
        return walletRepository.lockById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.WALLET_NOT_FOUND, "Wallet not found"));
    }

    public record LockedPair(Wallet from, Wallet to) {
    }
}
