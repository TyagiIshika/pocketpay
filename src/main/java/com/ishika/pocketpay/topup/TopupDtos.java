package com.ishika.pocketpay.topup;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

public final class TopupDtos {

    private TopupDtos() {
    }

    public record CreateTopupRequest(
            @NotNull @DecimalMin(value = "10.00", message = "minimum top-up is Rs 10")
            @DecimalMax(value = "50000.00", message = "maximum top-up is Rs 50,000") BigDecimal amount) {
    }

    public record TopupOrderResponse(String orderId, BigDecimal amount, TopupStatus status, String transactionId,
                                     Instant createdAt) {

        static TopupOrderResponse from(TopupOrder o) {
            return new TopupOrderResponse(o.getId(), com.ishika.pocketpay.common.Money.toRupees(o.getAmountPaise()),
                    o.getStatus(), o.getTransactionId(), o.getCreatedAt());
        }
    }

    /** Gateway webhook ka body. amountPaise bhi aata hai taaki hum cross-check kar sake. */
    public record GatewayEvent(String orderId, String status, String gatewayRef, Long amountPaise) {
    }

    public record WebhookAck(String orderId, TopupStatus orderStatus, boolean processedNow) {
    }
}
