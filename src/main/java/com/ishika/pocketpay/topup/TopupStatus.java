package com.ishika.pocketpay.topup;

/** CREATED -> PAID ya CREATED -> FAILED. Ek baar final state me gaya to wapas nahi badlega. */
public enum TopupStatus {
    CREATED,
    PAID,
    FAILED;

    public boolean isFinal() {
        return this != CREATED;
    }
}
