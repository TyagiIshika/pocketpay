package com.ishika.pocketpay.common;

/** Jab bhi koi business rule toote (balance kam, limit cross, etc.) ye exception throw karte hai. */
public class BusinessException extends RuntimeException {

    private final ErrorCode code;

    public BusinessException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public ErrorCode getCode() {
        return code;
    }
}
