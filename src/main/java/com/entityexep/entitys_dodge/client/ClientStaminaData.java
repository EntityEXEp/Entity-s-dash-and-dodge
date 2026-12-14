package com.entityexep.entitys_dodge.client;

import net.minecraft.util.Mth;

public class ClientStaminaData {
    private static boolean initialized = false;
    private static int charges = 3;
    private static int maxCharges = 3;
    private static int regenTicks = 0;
    private static int prevRegenTicks = 0;
    private static int regenNeededTicks = 35;
    private static int delayTicks = 0;

    private ClientStaminaData() {
    }

    public static void updateFromServer(
            int newCharges,
            int newMaxCharges,
            int newRegenTicks,
            int newRegenNeededTicks,
            int newDelayTicks
    ) {
        initialized = true;
        charges = newCharges;
        maxCharges = Math.max(1, newMaxCharges);
        regenTicks = Math.max(0, newRegenTicks);
        prevRegenTicks = regenTicks;
        regenNeededTicks = Math.max(1, newRegenNeededTicks);
        delayTicks = Math.max(0, newDelayTicks);
    }

    public static void tick() {
        if (!initialized) {
            return;
        }

        prevRegenTicks = regenTicks;

        if (delayTicks > 0) {
            delayTicks--;
            return;
        }

        if (charges < maxCharges) {
            regenTicks++;
            if (regenTicks >= regenNeededTicks) {
                charges++;
                regenTicks = 0;
                prevRegenTicks = 0;
            }
        } else {
            regenTicks = 0;
            prevRegenTicks = 0;
        }
    }

    public static void clear() {
        initialized = false;
        charges = 3;
        maxCharges = 3;
        regenTicks = 0;
        prevRegenTicks = 0;
        regenNeededTicks = 35;
        delayTicks = 0;
    }

    public static boolean isInitialized() {
        return initialized;
    }

    public static int getCharges() {
        return charges;
    }

    public static int getMaxCharges() {
        return maxCharges;
    }

    public static boolean isFull() {
        return charges >= maxCharges;
    }

    public static boolean hasCharge() {
        return !initialized || charges > 0;
    }

    public static boolean isRegenPaused() {
        return delayTicks > 0;
    }

    public static float getChargeFill(int index, float partialTick) {
        if (index < charges) {
            return 1.0F;
        }
        if (index == charges && regenNeededTicks > 0) {
            float smooth = (delayTicks == 0 && regenTicks >= prevRegenTicks)
                    ? Mth.lerp(partialTick, (float) prevRegenTicks, (float) regenTicks)
                    : (float) regenTicks;
            return Mth.clamp(smooth / (float) regenNeededTicks, 0.0F, 1.0F);
        }
        return 0.0F;
    }
}