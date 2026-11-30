package com.ishika.pocketpay.topup;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Webhook public URL pe aata hai, to koi bhi fake "payment SUCCESS" bhej sakta hai.
 * Isliye gateway body ko shared secret se HMAC-SHA256 sign karta hai, aur hum wahi signature
 * khud calculate karke match karte hai. Secret sirf hamare aur gateway ke paas hai.
 * (Razorpay / Cashfree real me isi tarah webhook verify karwate hai.)
 */
@Component
public class WebhookSigner {

    private static final String ALGO = "HmacSHA256";

    private final byte[] secret;

    public WebhookSigner(@Value("${pocketpay.gateway.webhook-secret}") String secret) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String sign(String body) {
        try {
            Mac mac = Mac.getInstance(ALGO);
            mac.init(new SecretKeySpec(secret, ALGO));
            return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not compute HMAC", e);
        }
    }

    /**
     * MessageDigest.isEqual constant-time compare karta hai.
     * Normal equals() pehla galat character milte hi ruk jata hai, jisse timing dekh ke attacker
     * signature ka andaza laga sakta hai (timing attack).
     */
    public boolean verify(String body, String signature) {
        if (signature == null) {
            return false;
        }
        byte[] expected = sign(body).getBytes(StandardCharsets.UTF_8);
        byte[] given = signature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, given);
    }
}
