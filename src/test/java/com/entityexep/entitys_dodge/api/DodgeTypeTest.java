package com.entityexep.entitys_dodge.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DodgeTypeTest {
    @Test
    void mapsCardinalAndDiagonalInputs() {
        assertEquals(DodgeType.ROLL_FORWARD, DodgeType.fromInput(1, 0));
        assertEquals(DodgeType.ROLL_FORWARD, DodgeType.fromInput(1, 1));
        assertEquals(DodgeType.ROLL_FORWARD, DodgeType.fromInput(1, -1));
        assertEquals(DodgeType.DASH_BACK, DodgeType.fromInput(-1, 0));
        assertEquals(DodgeType.DASH_BACK, DodgeType.fromInput(-1, 1));
        assertEquals(DodgeType.DASH_BACK, DodgeType.fromInput(-1, -1));
        assertEquals(DodgeType.DASH_LEFT, DodgeType.fromInput(0, 1));
        assertEquals(DodgeType.DASH_RIGHT, DodgeType.fromInput(0, -1));
        assertEquals(DodgeType.DASH_BACK, DodgeType.fromInput(0, 0));
    }

    @Test
    void forwardRollFlagMatchesOnlyRollForward() {
        assertTrue(DodgeType.ROLL_FORWARD.isForwardRoll());
        assertFalse(DodgeType.DASH_BACK.isForwardRoll());
        assertFalse(DodgeType.DASH_LEFT.isForwardRoll());
        assertFalse(DodgeType.DASH_RIGHT.isForwardRoll());
    }
}