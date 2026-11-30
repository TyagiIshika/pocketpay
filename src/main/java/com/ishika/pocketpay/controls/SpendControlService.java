package com.ishika.pocketpay.controls;

import com.ishika.pocketpay.common.BusinessException;
import com.ishika.pocketpay.common.ErrorCode;
import com.ishika.pocketpay.common.Money;
import com.ishika.pocketpay.config.AppConfig;
import com.ishika.pocketpay.transaction.Category;
import com.ishika.pocketpay.transaction.PaymentTransactionRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Teen ke transfer se pehle parent ke rules check karta hai.
 * Ye check wallet LOCK lene ke BAAD hota hai. Warna 2 parallel transfer dono "aaj ka kharch" same padh lete
 * aur milke daily limit cross kar dete.
 */
@Service
public class SpendControlService {

    private final SpendControlRepository spendControlRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final Clock clock;

    public SpendControlService(SpendControlRepository spendControlRepository,
                               PaymentTransactionRepository transactionRepository, Clock clock) {
        this.spendControlRepository = spendControlRepository;
        this.transactionRepository = transactionRepository;
        this.clock = clock;
    }

    public void checkTeenTransfer(Long teenUserId, Long teenWalletId, long amountPaise, Category category) {
        SpendControl control = spendControlRepository.findById(teenUserId)
                .orElseThrow(() -> new IllegalStateException("Spend controls missing for teen " + teenUserId));

        if (control.isFrozen()) {
            throw new BusinessException(ErrorCode.WALLET_FROZEN, "Your parent has paused spending from this wallet");
        }
        if (control.getBlockedCategories().contains(category)) {
            throw new BusinessException(ErrorCode.CATEGORY_BLOCKED,
                    "Payments in category " + category + " are blocked by your parent");
        }
        if (control.getPerTxnLimitPaise() != null && amountPaise > control.getPerTxnLimitPaise()) {
            throw new BusinessException(ErrorCode.PER_TRANSACTION_LIMIT_EXCEEDED,
                    "Max allowed per payment is Rs " + Money.toRupees(control.getPerTxnLimitPaise()));
        }

        long spentToday = spentTodayPaise(teenWalletId);
        if (spentToday + amountPaise > control.getDailyLimitPaise()) {
            long left = Math.max(0, control.getDailyLimitPaise() - spentToday);
            throw new BusinessException(ErrorCode.DAILY_LIMIT_EXCEEDED,
                    "Daily limit reached. You can spend Rs " + Money.toRupees(left) + " more today");
        }
    }

    public long spentTodayPaise(Long walletId) {
        return transactionRepository.sumOutgoingTransfersSince(walletId, startOfTodayIst());
    }

    private Instant startOfTodayIst() {
        return LocalDate.now(clock.withZone(AppConfig.IST)).atStartOfDay(AppConfig.IST).toInstant();
    }
}
