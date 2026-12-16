package com.entityexep.entitys_dodge.client;

import net.minecraft.util.Mth;

public class ClientStaminaData {
    private static final int DENIED_FLASH_DURATION = 6;

    private static boolean initialized = false;
    private static int charges = 3;
    private static int maxCharges = 3;
    private static int regenTicks = 0;
    private static int prevRegenTicks = 0;
    private static int regenNeededTicks = 35;
    private static int delayTicks = 0;

    private static int deniedFlashTicks = 0;
    private static int prevDeniedFlashTicks = 0;

    // Gameplay rules synced from the server's COMMON config
    private static int cooldownTicks = 23;
    private static int blockDodgeHungerThreshold = 0;
    private static boolean infiniteStaminaInCreative = false;
    private static boolean allowInAir = true;
    private static boolean allowInWater = true;
    private static boolean backstepWhenStill = true;
    private static boolean allowWhileUsingItem = false;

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
        maxCharges = Math.max(1, newMaxCharges);
        charges = Math.clamp(newCharges, 0, maxCharges);
        regenTicks = Math.max(0, newRegenTicks);
        prevRegenTicks = regenTicks;
        regenNeededTicks = Math.max(1, newRegenNeededTicks);
        delayTicks = Math.max(0, newDelayTicks);
    }

    public static void updateServerRules(
            int newCooldownTicks,
            int newBlockDodgeHungerThreshold,
            boolean newInfiniteInCreative,
            boolean newAllowInAir,
            boolean newAllowInWater,
            boolean newBackstepWhenStill
    ) {
        updateServerRules(
                newCooldownTicks,
                newBlockDodgeHungerThreshold,
                newInfiniteInCreative,
                newAllowInAir,
                newAllowInWater,
                newBackstepWhenStill,
                false
        );
    }

    public static void updateServerRules(
            int newCooldownTicks,
            int newBlockDodgeHungerThreshold,
            boolean newInfiniteInCreative,
            boolean newAllowInAir,
            boolean newAllowInWater,
            boolean newBackstepWhenStill,
            boolean newAllowWhileUsingItem
    ) {
        cooldownTicks = Math.max(1, newCooldownTicks);
        blockDodgeHungerThreshold = Math.clamp(newBlockDodgeHungerThreshold, -1, 20);
        infiniteStaminaInCreative = newInfiniteInCreative;
        allowInAir = newAllowInAir;
        allowInWater = newAllowInWater;
        backstepWhenStill = newBackstepWhenStill;
        allowWhileUsingItem = newAllowWhileUsingItem;
    }

    public static void tick() {
        prevDeniedFlashTicks = deniedFlashTicks;
        if (deniedFlashTicks > 0) {
            deniedFlashTicks--;
        }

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
        deniedFlashTicks = 0;
        prevDeniedFlashTicks = 0;
        cooldownTicks = 23;
        blockDodgeHungerThreshold = 0;
        infiniteStaminaInCreative = false;
        allowInAir = true;
        allowInWater = true;
        backstepWhenStill = true;
        allowWhileUsingItem = false;
    }

    public static boolean triggerDeniedFlash() {
        boolean fresh = deniedFlashTicks == 0;
        deniedFlashTicks = DENIED_FLASH_DURATION;
        prevDeniedFlashTicks = DENIED_FLASH_DURATION;
        return fresh;
    }

    public static boolean isFlashingDenied() {
        return deniedFlashTicks > 0;
    }

    public static float getDeniedFlashAlpha(float partialTick) {
        if (deniedFlashTicks <= 0 && prevDeniedFlashTicks <= 0) {
            return 0.0F;
        }
        float smooth = Mth.lerp(partialTick, (float) prevDeniedFlashTicks, (float) deniedFlashTicks);
        return Mth.clamp(smooth / (float) DENIED_FLASH_DURATION, 0.0F, 1.0F);
    }

    public static boolean isInitialized() {
        return initialized;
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

    public static int getCooldownTicks() {
        return cooldownTicks;
    }

    public static int getBlockDodgeHungerThreshold() {
        return blockDodgeHungerThreshold;
    }

    public static boolean isInfiniteStaminaInCreative() {
        return infiniteStaminaInCreative;
    }

    public static boolean isAirDodgeAllowed() {
        return allowInAir;
    }

    public static boolean isWaterDodgeAllowed() {
        return allowInWater;
    }

    public static boolean isBackstepWhenStill() {
        return backstepWhenStill;
    }

    public static boolean isAllowWhileUsingItem() {
        return allowWhileUsingItem;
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