package com.ishika.pocketpay.common;

import org.springframework.http.HttpStatus;

/**
 * Saare business errors ek jagah. Client ko stable "code" milta hai,
 * taaki app message ke text pe depend na kare.
 */
public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
    INVALID_AMOUNT(HttpStatus.BAD_REQUEST),
    SELF_TRANSFER(HttpStatus.BAD_REQUEST),
    MISSING_IDEMPOTENCY_KEY(HttpStatus.BAD_REQUEST),

    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED),
    INVALID_SIGNATURE(HttpStatus.UNAUTHORIZED),
    FORBIDDEN(HttpStatus.FORBIDDEN),

    USER_NOT_FOUND(HttpStatus.NOT_FOUND),
    WALLET_NOT_FOUND(HttpStatus.NOT_FOUND),
    ORDER_NOT_FOUND(HttpStatus.NOT_FOUND),

    PHONE_ALREADY_REGISTERED(HttpStatus.CONFLICT),
    IDEMPOTENCY_KEY_REUSED(HttpStatus.CONFLICT),

    INSUFFICIENT_BALANCE(HttpStatus.UNPROCESSABLE_ENTITY),
    WALLET_FROZEN(HttpStatus.UNPROCESSABLE_ENTITY),
    CATEGORY_BLOCKED(HttpStatus.UNPROCESSABLE_ENTITY),
    PER_TRANSACTION_LIMIT_EXCEEDED(HttpStatus.UNPROCESSABLE_ENTITY),
    DAILY_LIMIT_EXCEEDED(HttpStatus.UNPROCESSABLE_ENTITY),
    AMOUNT_MISMATCH(HttpStatus.UNPROCESSABLE_ENTITY),

    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
