package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.network.StaminaSyncPayload;
import net.minecraft.util.Mth;

public final class ClientStaminaData {
    private static final int PERFECT_FLASH_DURATION_TICKS = 10;
    private static final float PERFECT_FLASH_DURATION_F = 10.0F;
    private static final int EMPTY_FLASH_DURATION_TICKS = 10;
    private static final float EMPTY_FLASH_DURATION_F = 10.0F;

    private static boolean initialized = false;
    private static int charges = 3;
    private static int maxCharges = 3;
    private static int regenTicks = 0;
    private static int prevRegenTicks = 0;
    private static int regenNeededTicks = 52;
    private static int delayTicks = 0;

    private static int cooldownTicks = 0;
    private static int prevCooldownTicks = 0;
    private static int cooldownMaxTicks = 28;

    private static int perfectFlashTicks = 0;
    private static int prevPerfectFlashTicks = 0;

    private static int emptyFlashTicks = 0;
    private static int prevEmptyFlashTicks = 0;

    private static Config.Snapshot serverConfig = Config.defaultsSnapshot();
    private static boolean worldOverrideActive = false;

    private ClientStaminaData() {
    }

    public static void updateFromServer(
            StaminaSyncPayload.StaminaState stamina,
            StaminaSyncPayload.CooldownState cooldown,
            boolean perfectDodgeFlash,
            int lastProcessedRequestId
    ) {
        initialized = true;
        maxCharges = Math.max(1, stamina.maxCharges());
        regenNeededTicks = Math.max(1, stamina.regenNeededTicks());

        if (perfectDodgeFlash) {
            perfectFlashTicks = PERFECT_FLASH_DURATION_TICKS;
            prevPerfectFlashTicks = PERFECT_FLASH_DURATION_TICKS;
        }

        // Keep freshly predicted state intact if an older routine server sync arrives mid-flight
        if (ClientDodgeHandler.shouldIgnoreStaminaSync(lastProcessedRequestId)) {
            charges = Math.clamp(charges, 0, maxCharges);
            return;
        }

        charges = Math.clamp(stamina.charges(), 0, maxCharges);
        regenTicks = Math.max(0, stamina.regenTicks());
        prevRegenTicks = regenTicks;
        delayTicks = Math.max(0, stamina.delayTicks());

        cooldownTicks = Math.max(0, cooldown.ticks());
        prevCooldownTicks = cooldownTicks;
        cooldownMaxTicks = Math.max(1, cooldown.maxTicks());

        ClientDodgeHandler.onServerCooldownSynced(cooldownTicks, lastProcessedRequestId);
    }

    public static void updateServerRules(Config.Snapshot snapshot, boolean overrideActive) {
        serverConfig = snapshot != null ? snapshot : Config.defaultsSnapshot();
        worldOverrideActive = overrideActive;
    }

    public static void onPredictedDodge(int cooldownDurationTicks, boolean infinite) {
        cooldownMaxTicks = Math.max(1, cooldownDurationTicks);
        cooldownTicks = cooldownMaxTicks;
        prevCooldownTicks = cooldownTicks;

        if (!infinite && initialized) {
            boolean wasFull = charges >= maxCharges;
            if (charges > 0) {
                charges--;
            }
            if (serverConfig.resetRegenOnDodge() || wasFull) {
                regenTicks = 0;
                prevRegenTicks = 0;
            }
            int baseDelay = serverConfig.getStaminaRegenDelayTicks();
            delayTicks = charges == 0
                    ? Math.max(baseDelay, serverConfig.getDepletedRegenDelayTicks())
                    : baseDelay;
        }
    }

    public static void triggerEmptyFlash() {
        emptyFlashTicks = EMPTY_FLASH_DURATION_TICKS;
        prevEmptyFlashTicks = EMPTY_FLASH_DURATION_TICKS;
    }

    public static void tick() {
        prevCooldownTicks = cooldownTicks;
        if (cooldownTicks > 0) {
            cooldownTicks--;
        }

        prevPerfectFlashTicks = perfectFlashTicks;
        if (perfectFlashTicks > 0) {
            perfectFlashTicks--;
        }

        prevEmptyFlashTicks = emptyFlashTicks;
        if (emptyFlashTicks > 0) {
            emptyFlashTicks--;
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
            // Cap visual prediction just before completion and let the server grant the actual charge
            regenTicks = Math.clamp(regenTicks + 1L, 0, Math.max(0, regenNeededTicks - 1));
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
        regenNeededTicks = 52;
        delayTicks = 0;
        cooldownTicks = 0;
        prevCooldownTicks = 0;
        cooldownMaxTicks = 28;
        perfectFlashTicks = 0;
        prevPerfectFlashTicks = 0;
        emptyFlashTicks = 0;
        prevEmptyFlashTicks = 0;
        serverConfig = Config.defaultsSnapshot();
        worldOverrideActive = false;
    }

    public static Config.Snapshot getServerConfig() {
        return serverConfig;
    }

    public static boolean isWorldOverrideActive() {
        return worldOverrideActive;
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

    public static int getCooldownTicks() {
        return cooldownTicks;
    }

    public static boolean isFull() {
        return charges >= maxCharges && cooldownTicks <= 0 && emptyFlashTicks <= 0;
    }

    public static boolean hasCharge() {
        return !initialized || charges > 0;
    }

    public static boolean isRegenPaused() {
        return delayTicks > 0;
    }

    public static float getCooldownProgress(float partialTick) {
        if (cooldownTicks <= 0 && prevCooldownTicks <= 0) {
            return 0.0F;
        }
        float smooth = Mth.lerp(partialTick, (float) prevCooldownTicks, (float) cooldownTicks);
        return Mth.clamp(smooth / (float) Math.max(1, cooldownMaxTicks), 0.0F, 1.0F);
    }

    public static float getPerfectFlashProgress(float partialTick) {
        if (perfectFlashTicks <= 0 && prevPerfectFlashTicks <= 0) {
            return 0.0F;
        }
        float smooth = Mth.lerp(partialTick, (float) prevPerfectFlashTicks, (float) perfectFlashTicks);
        return Mth.clamp(smooth / PERFECT_FLASH_DURATION_F, 0.0F, 1.0F);
    }

    public static float getEmptyFlashProgress(float partialTick) {
        if (emptyFlashTicks <= 0 && prevEmptyFlashTicks <= 0) {
            return 0.0F;
        }
        float smooth = Mth.lerp(partialTick, (float) prevEmptyFlashTicks, (float) emptyFlashTicks);
        return Mth.clamp(smooth / EMPTY_FLASH_DURATION_F, 0.0F, 1.0F);
    }

    public static float getChargeFill(int index, float partialTick) {
        if (index < charges) {
            return 1.0F;
        }
        if (index == charges && regenNeededTicks > 0) {
            float smooth = (delayTicks == 0 && regenTicks >= prevRegenTicks)
                    ? Mth.lerp(partialTick, (float) prevRegenTicks, (float) regenTicks)
                    : (float) regenTicks;
            return Mth.clamp(smooth / (float) regenNeededTicks, 0.0F, 0.99F);
        }
        return 0.0F;
    }
}