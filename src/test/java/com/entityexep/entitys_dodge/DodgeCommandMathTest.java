package com.entityexep.entitys_dodge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class DodgeCommandMathTest {
    private static final double EPS = 1.0E-6;

    @Test
    void computesBonusForPlainAndAdditiveModifiers() {
        assertBonus(2.0, DodgeCommand.computeCommandBonus(3.0, 0.0, 0.0, 1.0, 5));
        assertBonus(0.0, DodgeCommand.computeCommandBonus(3.0, 0.0, 0.0, 1.0, 3));
        assertBonus(2.0, DodgeCommand.computeCommandBonus(3.0, 1.0, 0.0, 1.0, 6));
        assertBonus(-2.0, DodgeCommand.computeCommandBonus(3.0, 2.0, 0.0, 1.0, 3));
    }

    @Test
    void compensatesBaseAndTotalMultipliers() {
        // (3.0 + 1.0) * (1.0 + 0.5) = 6.0
        assertBonus(1.0, DodgeCommand.computeCommandBonus(3.0, 0.0, 0.5, 1.0, 6));
        // (3.0 + 2.0) * 2.0 = 10.0
        assertBonus(2.0, DodgeCommand.computeCommandBonus(3.0, 0.0, 0.0, 2.0, 10));
        // (3.0 + (20.0 / 1.5 - 3.0)) * 1.5 = 20.0
        assertBonus(20.0 / 1.5 - 3.0, DodgeCommand.computeCommandBonus(3.0, 0.0, 0.5, 1.0, 20));
        // (3.0 + 17.0) * 0.5 = 10.0
        assertBonus(17.0, DodgeCommand.computeCommandBonus(3.0, 0.0, 0.0, 0.5, 10));
    }

    @Test
    void returnsEmptyWhenMultiplierCancelsOrInputsAreNonFinite() {
        assertTrue(DodgeCommand.computeCommandBonus(3.0, 0.0, 0.0, 0.0, 5).isEmpty());
        assertTrue(DodgeCommand.computeCommandBonus(3.0, 0.0, -1.0, 1.0, 5).isEmpty());
        assertTrue(DodgeCommand.computeCommandBonus(3.0, 0.0, 0.0, 1.0E-7, 5).isEmpty());
        assertTrue(DodgeCommand.computeCommandBonus(3.0, Double.NaN, 0.0, 1.0, 5).isEmpty());
        assertTrue(DodgeCommand.computeCommandBonus(3.0, 0.0, 0.0, Double.POSITIVE_INFINITY, 5).isEmpty());
        assertTrue(DodgeCommand.computeCommandBonus(Double.NEGATIVE_INFINITY, 0.0, 0.0, 1.0, 5).isEmpty());
    }

    private static void assertBonus(double expected, OptionalDouble actual) {
        assertTrue(actual.isPresent(), "Expected bonus to be present");
        assertEquals(expected, actual.getAsDouble(), EPS);
    }
}