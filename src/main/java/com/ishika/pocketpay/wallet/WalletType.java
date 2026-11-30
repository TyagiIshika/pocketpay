package com.ishika.pocketpay.wallet;

/**
 * USER = kisi user ka wallet.
 * SYSTEM_TOPUP = system ka apna account. Top-up pe paisa isi se debit hota hai,
 * taaki double-entry me har credit ke saamne ek debit ho. Iska balance negative jata hai,
 * jo batata hai ki bahar (payment gateway) se kitna paisa system me aaya.
 */
public enum WalletType {
    USER,
    SYSTEM_TOPUP
}
