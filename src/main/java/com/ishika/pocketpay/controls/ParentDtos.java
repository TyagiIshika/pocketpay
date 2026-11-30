package com.ishika.pocketpay.controls;

import com.ishika.pocketpay.transaction.Category;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.Set;

public final class ParentDtos {

    private ParentDtos() {
    }

    public record UpdateControlsRequest(
            @NotNull @DecimalMin("0.00") @DecimalMax("50000.00") BigDecimal dailyLimit,
            @DecimalMin("1.00") @DecimalMax("50000.00") BigDecimal perTransactionLimit,
            boolean frozen,
            Set<Category> blockedCategories) {
    }

    public record ControlsResponse(BigDecimal dailyLimit, BigDecimal perTransactionLimit, boolean frozen,
                                   Set<Category> blockedCategories) {
    }

    public record TeenSummary(Long teenId, String name, String phone, BigDecimal balance, BigDecimal spentToday,
                              ControlsResponse controls) {
    }
}
