package com.wiremit.transfers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Task 2: tests that prove the fee calculation is correct.
 * The five cases are the ones given in the brief, plus a few edge cases.
 */
class FeeCalculatorTest {

    @ParameterizedTest(name = "amount {0} -> fee {1}")
    @CsvSource({
            "10.00,    2.00",    // minimum fee applies (3% = 0.30)
            "50.00,    2.00",    // minimum fee applies (3% = 1.50)
            "66.67,    2.00",    // 3% = 2.0001 -> rounds to 2.00
            "100.00,   3.00",    // 3% = 3.00
            "1000.00,  30.00"    // 3% = 30.00
    })
    void calculateFee_matchesExpectedResults(double amount, double expectedFee) {
        assertEquals(expectedFee, FeeCalculator.calculateFee(amount), 0.0001);
    }

    @Test
    void calculateFee_justAboveMinimumThreshold_usesPercentage() {
        // 3% of 66.67 is 2.0001, so the percentage wins by a hair.
        assertEquals(2.00, FeeCalculator.calculateFee(66.67), 0.0001);
    }

    @Test
    void calculateFee_atExactlyMinimum() {
        // 3% of 66.66 is 1.9998, so the minimum fee applies.
        assertEquals(2.00, FeeCalculator.calculateFee(66.66), 0.0001);
    }

    @Test
    void calculateFee_rejectsZeroAndNegative() {
        assertThrows(IllegalArgumentException.class, () -> FeeCalculator.calculateFee(0));
        assertThrows(IllegalArgumentException.class, () -> FeeCalculator.calculateFee(-100));
    }

    @Test
    void calculateTotal_addsFeeToAmount() {
        assertEquals(12.00, FeeCalculator.calculateTotal(10.00, 2.00), 0.0001);
        assertEquals(103.00, FeeCalculator.calculateTotal(100.00, 3.00), 0.0001);
        assertEquals(1030.00, FeeCalculator.calculateTotal(1000.00, 30.00), 0.0001);
    }

    @Test
    void roundToCents_roundsHalfUp() {
        assertEquals(2.35, FeeCalculator.roundToCents(2.345), 0.0001);
        assertEquals(2.34, FeeCalculator.roundToCents(2.344), 0.0001);
    }

    @Test
    void theOriginalBugsAreGone() {
        // The original used 0.3 instead of 0.03: 10 * 0.3 would have been 3.00.
        assertNotEquals(3.00, FeeCalculator.calculateFee(10.00), 0.0001);
        // The original compared instead of assigning, so 50 returned 1.5 and then 2 by luck of
        // rounding. Assert the minimum fee is genuinely applied.
        assertEquals(2.00, FeeCalculator.calculateFee(50.00), 0.0001);
        // The original used round() to whole dollars, which destroyed the cents on 240.
        assertEquals(7.20, FeeCalculator.calculateFee(240.00), 0.0001);
    }
}
