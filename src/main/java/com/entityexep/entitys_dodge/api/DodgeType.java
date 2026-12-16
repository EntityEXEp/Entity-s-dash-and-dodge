package com.entityexep.entitys_dodge.api;

import java.util.Locale;

public enum DodgeType {
    ROLL_FORWARD,
    DASH_BACK,
    DASH_LEFT,
    DASH_RIGHT;

    public boolean isForwardRoll() {
        return this == ROLL_FORWARD;
    }

    public static DodgeType fromInput(int forward, int strafe) {
        if (forward > 0) {
            return ROLL_FORWARD;
        }
        if (forward < 0) {
            return DASH_BACK;
        }
        if (strafe > 0) {
            return DASH_LEFT;
        }
        if (strafe < 0) {
            return DASH_RIGHT;
        }
        return DASH_BACK;
    }

    public static DodgeType fromOrdinal(int ordinal) {
        DodgeType[] values = values();
        return values[Math.clamp(ordinal, 0, values.length - 1)];
    }

    public static DodgeType fromName(String name) {
        if (name == null || name.isBlank()) {
            return DASH_BACK;
        }
        try {
            return valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return DASH_BACK;
        }
    }
}