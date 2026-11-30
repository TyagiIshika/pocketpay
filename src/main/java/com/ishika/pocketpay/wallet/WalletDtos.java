package com.ishika.pocketpay.wallet;

import com.ishika.pocketpay.ledger.EntryDirection;
import com.ishika.pocketpay.transaction.Category;
import com.ishika.pocketpay.transaction.TxnType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class WalletDtos {

    private WalletDtos() {
    }

    public record BalanceResponse(Long walletId, BigDecimal balance, String currency) {
    }

    public record StatementItem(String transactionId, TxnType type, EntryDirection direction, BigDecimal amount,
                                BigDecimal balanceAfter, String counterparty, Category category, String note,
                                Instant createdAt) {
    }

    public record StatementPage(List<StatementItem> items, int page, int size, long totalItems, int totalPages) {
    }
}
