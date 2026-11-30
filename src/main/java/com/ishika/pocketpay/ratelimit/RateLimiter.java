package com.ishika.pocketpay.ratelimit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Token bucket rate limiter (per user).
 *
 * Har user ki ek "balti" hai jisme max N tokens aate hai. Har request 1 token khati hai.
 * Tokens dheere dheere wapas bharte hai (N per minute). Balti khali = 429 Too Many Requests.
 * Fayda: thoda burst allow hota hai, par lagatar spam nahi.
 *
 * Note: ye in-memory hai, yaani ek server ke liye theek hai. Multiple servers ho to
 * ye counter Redis me rakhna padega taaki sab servers same count dekhe.
 */
@Component
public class RateLimiter {

    private final long capacity;
    private final double refillPerMilli;
    private final Clock clock;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public RateLimiter(@Value("${pocketpay.rate-limit.transfers-per-minute}") long perMinute, Clock clock) {
        this.capacity = perMinute;
        this.refillPerMilli = perMinute / 60_000.0;
        this.clock = clock;
    }

    public boolean tryAcquire(String key) {
        return buckets.computeIfAbsent(key, k -> new Bucket(capacity, clock.millis()))
                .tryAcquire(clock.millis(), capacity, refillPerMilli);
    }

    private static final class Bucket {
        private double tokens;
        private long lastRefillMillis;

        Bucket(long tokens, long now) {
            this.tokens = tokens;
            this.lastRefillMillis = now;
        }

        // synchronized: same user ki 2 parallel requests ek hi token na kha jaye
        synchronized boolean tryAcquire(long now, long capacity, double refillPerMilli) {
            long elapsed = Math.max(0, now - lastRefillMillis);
            tokens = Math.min(capacity, tokens + elapsed * refillPerMilli);
            lastRefillMillis = now;
            if (tokens >= 1) {
                tokens -= 1;
                return true;
            }
            return false;
        }
    }
}
