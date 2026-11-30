package com.ishika.pocketpay.common;

import java.time.Instant;

/** Har error response ka same shape: { code, message, timestamp } */
public record ApiError(String code, String message, Instant timestamp) {

    public static ApiError of(String code, String message) {
        return new ApiError(code, message, Instant.now());
    }
}
