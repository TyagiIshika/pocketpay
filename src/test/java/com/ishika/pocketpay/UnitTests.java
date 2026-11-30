package com.ishika.pocketpay;

import com.ishika.pocketpay.common.BusinessException;
import com.ishika.pocketpay.common.Money;
import com.ishika.pocketpay.ratelimit.RateLimiter;
import com.ishika.pocketpay.topup.WebhookSigner;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Chhote unit tests jinke liye Spring context nahi chahiye. */
class UnitTests {

    @Nested
    class MoneyTest {
        @Test
        void convertsBothWays() {
            assertThat(Money.toPaise(new BigDecimal("125.50"))).isEqualTo(12550);
            assertThat(Money.toPaise(new BigDecimal("10"))).isEqualTo(1000);
            assertThat(Money.toRupees(12550)).isEqualByComparingTo("125.50");
        }

        @Test
        void rejectsFractionsOfAPaisa() {
            assertThatThrownBy(() -> Money.toPaise(new BigDecimal("1.005"))).isInstanceOf(BusinessException.class);
        }
    }

    @Nested
    class RateLimiterTest {
        /** Test ke liye ghadi jise hum khud aage badha sake */
        static class MutableClock extends Clock {
            Instant now = Instant.parse("2026-01-01T00:00:00Z");

            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now;
            }
        }

        @Test
        void allowsBurstThenBlocksThenRefills() {
            MutableClock clock = new MutableClock();
            RateLimiter limiter = new RateLimiter(3, clock);

            assertThat(limiter.tryAcquire("u1")).isTrue();
            assertThat(limiter.tryAcquire("u1")).isTrue();
            assertThat(limiter.tryAcquire("u1")).isTrue();
            assertThat(limiter.tryAcquire("u1")).isFalse();
            // Doosre user ki apni alag balti hai
            assertThat(limiter.tryAcquire("u2")).isTrue();

            // 3 per minute = har 20 second me 1 token
            clock.now = clock.now.plusSeconds(20);
            assertThat(limiter.tryAcquire("u1")).isTrue();
            assertThat(limiter.tryAcquire("u1")).isFalse();
        }
    }

    @Nested
    class WebhookSignerTest {
        @Test
        void verifiesOnlyMatchingSignature() {
            WebhookSigner signer = new WebhookSigner("secret");
            String sig = signer.sign("{\"a\":1}");
            assertThat(signer.verify("{\"a\":1}", sig)).isTrue();
            assertThat(signer.verify("{\"a\":2}", sig)).isFalse();
            assertThat(new WebhookSigner("other").verify("{\"a\":1}", sig)).isFalse();
            assertThat(signer.verify("{\"a\":1}", null)).isFalse();
        }
    }
}
