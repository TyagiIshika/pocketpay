package com.ishika.pocketpay.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Paisa ko kabhi double me store nahi karna (0.1 + 0.2 wala floating point issue).
 * Isliye andar sab kuch paise (long) me rakha hai, aur API pe rupees (BigDecimal) dikhate hai.
 */
public final class Money {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private Money() {
    }

    /** 125.50 rupees -> 12550 paise. 2 se zyada decimal aaye to reject. */
    public static long toPaise(BigDecimal rupees) {
        if (rupees == null) {
            throw new BusinessException(ErrorCode.INVALID_AMOUNT, "Amount is required");
        }
        if (rupees.stripTrailingZeros().scale() > 2) {
            throw new BusinessException(ErrorCode.INVALID_AMOUNT, "Amount can have at most 2 decimal places");
        }
        return rupees.multiply(HUNDRED).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
    }

    /** 12550 paise -> 125.50 rupees */
    public static BigDecimal toRupees(long paise) {
        return BigDecimal.valueOf(paise).divide(HUNDRED, 2, RoundingMode.UNNECESSARY);
    }
}
