package com.entityexep.entitys_dodge.api;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.DodgeAttachments;
import com.entityexep.entitys_dodge.DodgeEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Public facade for reading and modifying Entity's Dash &amp; Dodge player state.
 * Authoritative stamina, cooldown, and i-frame values are stored on the logical server.
 */
public final class DodgeApi {
    private DodgeApi() {
    }

    public static int getMaxStaminaCharges() {
        return Config.MAX_STAMINA_CHARGES.get();
    }

    public static int getStaminaCharges(Player player) {
        int max = getMaxStaminaCharges();
        int charges = player.getData(DodgeAttachments.STAMINA_CHARGES);
        return charges < 0 ? max : Math.clamp(charges, 0, max);
    }

    public static void setStaminaCharges(ServerPlayer player, int charges) {
        int max = getMaxStaminaCharges();
        int clamped = Math.clamp(charges, 0, max);
        player.setData(DodgeAttachments.STAMINA_CHARGES, clamped);
        if (clamped >= max) {
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, 0);
        }
        DodgeEvents.syncStamina(player);
    }

    /**
     * Adds or subtracts stamina charges on the server and syncs the updated HUD state to the player.
     *
     * @return the resulting clamped stamina charge count
     */
    public static int addStaminaCharges(ServerPlayer player, int delta) {
        int current = getStaminaCharges(player);
        int updated = Math.clamp((long) current + delta, 0, getMaxStaminaCharges());
        if (delta > 0 && updated > current) {
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, 0);
        }
        setStaminaCharges(player, updated);
        return updated;
    }

    public static int getRemainingIFrameTicks(Player player) {
        return Math.max(0, player.getData(DodgeAttachments.IFRAME_TICKS));
    }

    public static boolean hasActiveIFrames(Player player) {
        return getRemainingIFrameTicks(player) > 0;
    }

    public static int getRemainingCooldownTicks(Player player) {
        return Math.max(0, player.getData(DodgeAttachments.COOLDOWN_TICKS));
    }

    public static boolean isOnCooldown(Player player) {
        return getRemainingCooldownTicks(player) > 0;
    }

    public static int getEffectiveRegenTicks(Player player) {
        return DodgeEvents.getEffectiveRegenTicks(player);
    }

    public static DodgeType getLastDodgeType(Player player) {
        return DodgeType.fromName(player.getData(DodgeAttachments.LAST_DODGE_TYPE));
    }
}