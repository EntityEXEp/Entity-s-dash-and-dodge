package com.entityexep.entitys_dodge.api;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.DodgeAttachments;
import com.entityexep.entitys_dodge.DodgeAttributes;
import com.entityexep.entitys_dodge.DodgeEvents;
import com.entityexep.entitys_dodge.DodgeRules;
import com.entityexep.entitys_dodge.ServerWorldConfig;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;

/**
 * Public API facade for Entity's Dash &amp; Dodge.
 * Safe for external mods to query player dodge state, stamina, and attributes.
 * <p>
 * Note: methods reading runtime attachments ({@link #getStaminaCharges},
 * {@link #getRemainingCooldownTicks}, {@link #getRemainingIFrameTicks},
 * {@link #isDodgeInvulnerable}, {@link #isActivelyDodging},
 * {@link #isDolphinLeaping}, and {@link #getLastDodgeType}) are server-authoritative.
 */
public final class DodgeAPI {
    private DodgeAPI() {
    }

    public static Holder<Attribute> maxStaminaAttribute() {
        return DodgeAttributes.MAX_STAMINA;
    }

    public static Holder<Attribute> staminaRegenSpeedAttribute() {
        return DodgeAttributes.STAMINA_REGEN_SPEED;
    }

    public static Holder<Attribute> dodgePowerAttribute() {
        return DodgeAttributes.DODGE_POWER;
    }

    public static Holder<Attribute> iFrameDurationAttribute() {
        return DodgeAttributes.IFRAME_DURATION;
    }

    public static Holder<Attribute> cooldownMultiplierAttribute() {
        return DodgeAttributes.COOLDOWN_MULTIPLIER;
    }

    /**
     * Returns the effective server config snapshot (or the synced snapshot on multiplayer clients).
     */
    public static Config.Snapshot getEffectiveServerConfig() {
        return ServerWorldConfig.getSyncedOrEffectiveSnapshot();
    }

    public static int getMaxStaminaCharges(Player player) {
        return DodgeRules.computeMaxStaminaCharges(
                player,
                ServerWorldConfig.getSnapshotForLevel(player.level().isClientSide())
        );
    }

    /**
     * Server-authoritative current stamina charges for the player.
     */
    public static int getStaminaCharges(Player player) {
        int maxCharges = getMaxStaminaCharges(player);
        int charges = player.getData(DodgeAttachments.STAMINA_CHARGES);
        if (charges < 0) {
            return maxCharges;
        }
        return Mth.clamp(charges, 0, maxCharges);
    }

    public static void setStaminaCharges(ServerPlayer player, int charges) {
        int maxCharges = getMaxStaminaCharges(player);
        int clamped = Mth.clamp(charges, 0, maxCharges);
        player.setData(DodgeAttachments.STAMINA_CHARGES, clamped);
        if (clamped >= maxCharges) {
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, 0);
        }
        DodgeEvents.syncStamina(player);
    }

    public static void addStaminaCharges(ServerPlayer player, int delta) {
        setStaminaCharges(player, getStaminaCharges(player) + delta);
    }

    /**
     * Server-authoritative remaining cooldown ticks before the next dodge.
     */
    public static int getRemainingCooldownTicks(Player player) {
        return Math.max(0, player.getData(DodgeAttachments.COOLDOWN_TICKS));
    }

    /**
     * Updates the player's dodge cooldown ticks on the server and syncs the new state to the client.
     */
    public static void setCooldownTicks(ServerPlayer player, int ticks) {
        int clamped = Math.max(0, ticks);
        player.setData(DodgeAttachments.COOLDOWN_TICKS, clamped);
        if (clamped > 0) {
            DodgeEvents.recordCooldownMax(player, clamped);
        } else {
            DodgeEvents.clearCooldownMax(player);
        }
        DodgeEvents.syncStamina(player);
    }

    /**
     * Server-authoritative remaining dodge i-frame ticks.
     */
    public static int getRemainingIFrameTicks(Player player) {
        return Math.max(0, player.getData(DodgeAttachments.IFRAME_TICKS));
    }

    /**
     * Updates the player's dodge i-frame ticks on the server.
     */
    public static void setIFrameTicks(ServerPlayer player, int ticks) {
        int clamped = Math.max(0, ticks);
        player.setData(DodgeAttachments.IFRAME_TICKS, clamped);
        if (clamped == 0) {
            player.setData(DodgeAttachments.PERFECT_DODGE_TRIGGERED, false);
        }
    }

    /**
     * Server-authoritative check for active dodge invincibility frames.
     */
    public static boolean isDodgeInvulnerable(Player player) {
        return getRemainingIFrameTicks(player) > 0;
    }

    /**
     * Server-authoritative check for whether the player is currently mid-dodge.
     */
    public static boolean isActivelyDodging(Player player) {
        return player.getData(DodgeAttachments.ACTIVE_DODGE_TICKS) > 0;
    }

    /**
     * Server-authoritative check for whether the player is airborne in a dolphin leap.
     */
    public static boolean isDolphinLeaping(Player player) {
        return Boolean.TRUE.equals(player.getData(DodgeAttachments.SWIM_LEAP_AIRBORNE));
    }

    /**
     * Server-authoritative last executed dodge type.
     */
    public static DodgeType getLastDodgeType(Player player) {
        return DodgeAttachments.parseDodgeType(player.getData(DodgeAttachments.LAST_DODGE_TYPE));
    }

    public static boolean canPlayerDodgeInState(Player player) {
        return DodgeRules.canDodgeInState(
                player,
                ServerWorldConfig.getSnapshotForLevel(player.level().isClientSide())
        );
    }
}