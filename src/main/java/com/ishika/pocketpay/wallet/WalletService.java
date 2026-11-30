package com.ishika.pocketpay.wallet;

import com.ishika.pocketpay.common.BusinessException;
import com.ishika.pocketpay.common.ErrorCode;
import com.ishika.pocketpay.common.Money;
import com.ishika.pocketpay.ledger.LedgerEntry;
import com.ishika.pocketpay.ledger.LedgerEntryRepository;
import com.ishika.pocketpay.transaction.PaymentTransaction;
import com.ishika.pocketpay.transaction.PaymentTransactionRepository;
import com.ishika.pocketpay.user.User;
import com.ishika.pocketpay.user.UserRepository;
import com.ishika.pocketpay.wallet.WalletDtos.BalanceResponse;
import com.ishika.pocketpay.wallet.WalletDtos.StatementItem;
import com.ishika.pocketpay.wallet.WalletDtos.StatementPage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class WalletService {

    private static final int MAX_PAGE_SIZE = 100;

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public WalletService(WalletRepository walletRepository, LedgerEntryRepository ledgerEntryRepository,
                         PaymentTransactionRepository transactionRepository, UserRepository userRepository) {
        this.walletRepository = walletRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Wallet createWalletFor(Long userId) {
        return walletRepository.save(new Wallet(userId, WalletType.USER));
    }

    public Wallet getByUserId(Long userId) {
        return walletRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.WALLET_NOT_FOUND, "Wallet not found"));
    }

    public Wallet getSystemTopupWallet() {
        return walletRepository.findFirstByType(WalletType.SYSTEM_TOPUP)
                .orElseThrow(() -> new IllegalStateException("System top-up wallet is missing"));
    }

    @Transactional(readOnly = true)
    public BalanceResponse balance(Long userId) {
        Wallet wallet = getByUserId(userId);
        return new BalanceResponse(wallet.getId(), Money.toRupees(wallet.getBalancePaise()), wallet.getCurrency());
    }

    /**
     * Passbook jaisa statement. Ledger entries se banta hai (naya sabse upar).
     * N+1 queries se bachne ke liye transactions aur users ek saath batch me fetch kiye hai.
     */
    @Transactional(readOnly = true)
    public StatementPage statement(Long userId, int page, int size) {
        Wallet wallet = getByUserId(userId);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<LedgerEntry> entries = ledgerEntryRepository.findByWalletIdOrderByIdDesc(
                wallet.getId(), PageRequest.of(Math.max(page, 0), safeSize));

        Set<String> txnIds = entries.stream().map(LedgerEntry::getTransactionId).collect(Collectors.toSet());
        Map<String, PaymentTransaction> txns = byId(transactionRepository.findAllById(txnIds), PaymentTransaction::getId);

        // Har txn ka "doosra" wallet = counterparty
        Set<Long> otherWalletIds = txns.values().stream()
                .map(t -> t.getFromWalletId().equals(wallet.getId()) ? t.getToWalletId() : t.getFromWalletId())
                .collect(Collectors.toSet());
        Map<Long, Wallet> wallets = byId(walletRepository.findAllById(otherWalletIds), Wallet::getId);
        Set<Long> userIds = wallets.values().stream().map(Wallet::getUserId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<Long, User> users = byId(userRepository.findAllById(userIds), User::getId);

        List<StatementItem> items = entries.stream().map(e -> {
            PaymentTransaction t = txns.get(e.getTransactionId());
            Long otherWalletId = t.getFromWalletId().equals(wallet.getId()) ? t.getToWalletId() : t.getFromWalletId();
            Wallet other = wallets.get(otherWalletId);
            String counterparty = (other == null || other.isSystem())
                    ? "Wallet top-up"
                    : users.get(other.getUserId()).getName() + " (" + users.get(other.getUserId()).getPhone() + ")";
            return new StatementItem(t.getId(), t.getType(), e.getDirection(), Money.toRupees(e.getAmountPaise()),
                    Money.toRupees(e.getBalanceAfterPaise()), counterparty, t.getCategory(), t.getNote(),
                    e.getCreatedAt());
        }).toList();

        return new StatementPage(items, entries.getNumber(), entries.getSize(),
                entries.getTotalElements(), entries.getTotalPages());
    }

    private static <K, V> Map<K, V> byId(Collection<V> values, Function<V, K> key) {
        return values.stream().collect(Collectors.toMap(key, Function.identity()));
    }
}
