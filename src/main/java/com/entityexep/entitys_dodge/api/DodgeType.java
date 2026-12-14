package com.entityexep.entitys_dodge.api;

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
}