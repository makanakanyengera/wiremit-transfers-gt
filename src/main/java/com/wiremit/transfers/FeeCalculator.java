package com.wiremit.transfers;

/**
 * Task 2: the fee calculation, fixed.
 *
 * The original function had four defects:
 *   1. amount * 0.3  - the fee is 3%, so the multiplier must be 0.03.
 *   2. fee == 2      - a comparison, not an assignment. The minimum fee was never applied.
 *   3. round(fee)    - rounds to a whole USD, losing the cents a money amount needs.
 *   4. no validation - a negative or zero amount produced a nonsense fee.
 *
 * Rules: 3% of the amount, minimum USD 2.00. Money is handled in BigDecimal with
 * scale 2 and HALF_UP rounding, which is the convention for currency.
 */
public final class FeeCalculator {

    public static final double RATE = 0.03;
    public static final double MIN_FEE = 2.00;

    private FeeCalculator() {
    }

    public static double calculateFee(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
        double fee = amount * RATE;
        if (fee < MIN_FEE) {
            fee = MIN_FEE;
        }
        return roundToCents(fee);
    }

    public static double calculateTotal(double amount, double fee) {
        return roundToCents(amount + fee);
    }

    /** Rounds to 2 decimal places, half up - standard for money. */
    public static double roundToCents(double value) {
        return java.math.BigDecimal.valueOf(value)
                .setScale(2, java.math.RoundingMode.HALF_UP)
                .doubleValue();
    }
}
