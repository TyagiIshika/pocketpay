package com.ishika.pocketpay.transaction;

import com.ishika.pocketpay.auth.AuthUser;
import com.ishika.pocketpay.common.BusinessException;
import com.ishika.pocketpay.common.ErrorCode;
import com.ishika.pocketpay.common.Money;
import com.ishika.pocketpay.controls.SpendControlService;
import com.ishika.pocketpay.ledger.EntryDirection;
import com.ishika.pocketpay.ledger.LedgerEntryRepository;
import com.ishika.pocketpay.ledger.LedgerService;
import com.ishika.pocketpay.transaction.TransferDtos.TransferRequest;
import com.ishika.pocketpay.transaction.TransferDtos.TransferResponse;
import com.ishika.pocketpay.user.Role;
import com.ishika.pocketpay.user.User;
import com.ishika.pocketpay.user.UserRepository;
import com.ishika.pocketpay.wallet.Wallet;
import com.ishika.pocketpay.wallet.WalletLocker;
import com.ishika.pocketpay.wallet.WalletService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;

/**
 * P2P transfer. Sabse important class hai project ki.
 *
 * Ek transfer ke steps:
 * 1. Same Idempotency-Key pehle aa chuki hai? To purana result wapas do (paisa dobara mat kaato)
 * 2. Dono wallets LOCK karo (fixed order me, deadlock se bachne ke liye)
 * 3. Teen hai to parent controls check karo
 * 4. Balance check karo
 * 5. Transaction + 2 ledger entries likho
 * Step 2-5 ek hi DB transaction me hai: ya sab hoga, ya kuch nahi.
 */
@Service
public class TransferService {

    private static final Logger log = LoggerFactory.getLogger(TransferService.class);
    private static final int MAX_IDEMPOTENCY_KEY_LENGTH = 64;

    private final UserRepository userRepository;
    private final WalletService walletService;
    private final WalletLocker walletLocker;
    private final SpendControlService spendControlService;
    private final LedgerService ledgerService;
    private final PaymentTransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final TransactionTemplate txTemplate;
    private final Clock clock;

    public TransferService(UserRepository userRepository, WalletService walletService, WalletLocker walletLocker,
                           SpendControlService spendControlService, LedgerService ledgerService,
                           PaymentTransactionRepository transactionRepository,
                           LedgerEntryRepository ledgerEntryRepository, TransactionTemplate txTemplate,
                           Clock clock) {
        this.userRepository = userRepository;
        this.walletService = walletService;
        this.walletLocker = walletLocker;
        this.spendControlService = spendControlService;
        this.ledgerService = ledgerService;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.txTemplate = txTemplate;
        this.clock = clock;
    }

    public TransferResponse transfer(AuthUser sender, String idempotencyKey, TransferRequest req) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
            throw new BusinessException(ErrorCode.MISSING_IDEMPOTENCY_KEY,
                    "Idempotency-Key header must be 1-" + MAX_IDEMPOTENCY_KEY_LENGTH + " characters");
        }
        long amountPaise = Money.toPaise(req.amount());
        User receiver = userRepository.findByPhone(req.toPhone())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "No PocketPay user with this phone"));
        if (receiver.getId().equals(sender.id())) {
            throw new BusinessException(ErrorCode.SELF_TRANSFER, "You cannot send money to yourself");
        }
        Wallet senderWallet = walletService.getByUserId(sender.id());
        Wallet receiverWallet = walletService.getByUserId(receiver.getId());

        // Fast path: retry aaya hai to DB lock lene se pehle hi purana result de do
        Optional<PaymentTransaction> existing =
                transactionRepository.findByInitiatorUserIdAndIdempotencyKey(sender.id(), idempotencyKey);
        if (existing.isPresent()) {
            return replay(existing.get(), receiver, receiverWallet.getId(), amountPaise, req.category());
        }

        try {
            return txTemplate.execute(status -> {
                WalletLocker.LockedPair locked = walletLocker.lockBoth(senderWallet.getId(), receiverWallet.getId());
                // Lock milne tak koi same key wali parallel request commit kar chuki ho sakti hai, to dobara check
                Optional<PaymentTransaction> raced =
                        transactionRepository.findByInitiatorUserIdAndIdempotencyKey(sender.id(), idempotencyKey);
                if (raced.isPresent()) {
                    return replay(raced.get(), receiver, receiverWallet.getId(), amountPaise, req.category());
                }
                return execute(sender, idempotencyKey, req, amountPaise, receiver, locked);
            });
        } catch (DataIntegrityViolationException e) {
            // Unique constraint (user + idempotency key) ne parallel duplicate pakad liya. Jo jeeta uska result do.
            log.info("Duplicate idempotency key {} for user {}, returning original result", idempotencyKey, sender.id());
            PaymentTransaction original = transactionRepository
                    .findByInitiatorUserIdAndIdempotencyKey(sender.id(), idempotencyKey)
                    .orElseThrow(() -> e);
            return replay(original, receiver, receiverWallet.getId(), amountPaise, req.category());
        }
    }

    private TransferResponse execute(AuthUser sender, String idempotencyKey, TransferRequest req, long amountPaise,
                                     User receiver, WalletLocker.LockedPair locked) {
        Wallet from = locked.from();
        Wallet to = locked.to();

        if (sender.role() == Role.TEEN) {
            spendControlService.checkTeenTransfer(sender.id(), from.getId(), amountPaise, req.category());
        }
        if (from.getBalancePaise() < amountPaise) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_BALANCE,
                    "Insufficient balance. Available: Rs " + Money.toRupees(from.getBalancePaise()));
        }

        PaymentTransaction txn = transactionRepository.saveAndFlush(new PaymentTransaction(
                TxnType.TRANSFER, from.getId(), to.getId(), amountPaise, req.category(),
                req.note() == null ? null : req.note().trim(), sender.id(), idempotencyKey, clock.instant()));
        ledgerService.post(txn, from, to);

        log.info("Transfer {} of {} paise from wallet {} to wallet {}", txn.getId(), amountPaise, from.getId(), to.getId());
        return new TransferResponse(txn.getId(), "SUCCESS", Money.toRupees(amountPaise), receiver.getPhone(),
                receiver.getName(), txn.getCategory(), Money.toRupees(from.getBalancePaise()),
                txn.getCreatedAt(), false);
    }

    /**
     * Same key ke saath alag request (amount/receiver/category alag) aayi to ye client ka bug hai.
     * Use chupchap purana result nahi dena, 409 dena hai.
     */
    private TransferResponse replay(PaymentTransaction txn, User receiver, Long receiverWalletId,
                                    long amountPaise, Category category) {
        boolean samePayload = txn.getAmountPaise() == amountPaise
                && txn.getToWalletId().equals(receiverWalletId)
                && Objects.equals(txn.getCategory(), category);
        if (!samePayload) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_KEY_REUSED,
                    "This Idempotency-Key was already used for a different payment");
        }
        long senderBalanceAfter = ledgerEntryRepository.findByTransactionId(txn.getId()).stream()
                .filter(e -> e.getDirection() == EntryDirection.DEBIT)
                .findFirst().orElseThrow().getBalanceAfterPaise();
        return new TransferResponse(txn.getId(), "SUCCESS", Money.toRupees(txn.getAmountPaise()),
                receiver.getPhone(), receiver.getName(), txn.getCategory(), Money.toRupees(senderBalanceAfter),
                txn.getCreatedAt(), true);
    }
}
