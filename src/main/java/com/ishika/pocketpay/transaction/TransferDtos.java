package com.ishika.pocketpay.transaction;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public final class TransferDtos {

    private TransferDtos() {
    }

    public record TransferRequest(
            @NotNull @Pattern(regexp = "\\d{10}", message = "must be exactly 10 digits") String toPhone,
            @NotNull @DecimalMin(value = "1.00", message = "minimum transfer is Rs 1")
            @DecimalMax(value = "100000.00", message = "maximum transfer is Rs 1,00,000") BigDecimal amount,
            @NotNull Category category,
            @Size(max = 140) String note) {
    }

    /** replayed = true matlab ye naya transfer nahi hua, same Idempotency-Key ka purana result wapas diya. */
    public record TransferResponse(String transactionId, String status, BigDecimal amount, String toPhone,
                                   String toName, Category category, BigDecimal balanceAfter,
                                   Instant createdAt, boolean replayed) {
    }
}
