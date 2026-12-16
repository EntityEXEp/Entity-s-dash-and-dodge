package com.entityexep.entitys_dodge.api;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Base NeoForge event fired on the logical server for Entity's Dash &amp; Dodge actions.
 */
public abstract class DodgeEvent extends PlayerEvent {
    private final DodgeType dodgeType;

    protected DodgeEvent(Player player, DodgeType dodgeType) {
        super(player);
        this.dodgeType = dodgeType;
    }

    public DodgeType getDodgeType() {
        return dodgeType;
    }

    /**
     * Fired on the server before a dodge impulse is applied.
     * Cancel this event to prevent the dodge, or adjust its power, upward lift,
     * stamina cost, i-frame duration, and cooldown.
     */
    public static class Pre extends DodgeEvent implements ICancellableEvent {
        private final Vec3 direction;
        private final boolean onGround;
        private final boolean inWater;
        private final boolean swimming;
        private double power;
        private double upwardLift;
        private int staminaCost;
        private int iFrameTicks;
        private int cooldownTicks;

        /**
         * @deprecated Use the full constructor with direction, movement state, upward lift, and cooldown.
         */
        @Deprecated(forRemoval = true, since = "1.1.0")
        public Pre(Player player, DodgeType dodgeType, double power, int staminaCost, int iFrameTicks) {
            this(player, dodgeType, Vec3.ZERO, true, false, false, power, 0.10, staminaCost, iFrameTicks, 23);
        }

        public Pre(
                Player player,
                DodgeType dodgeType,
                Vec3 direction,
                boolean onGround,
                boolean inWater,
                boolean swimming,
                double power,
                double upwardLift,
                int staminaCost,
                int iFrameTicks,
                int cooldownTicks
        ) {
            super(player, dodgeType);
            this.direction = direction;
            this.onGround = onGround;
            this.inWater = inWater;
            this.swimming = swimming;
            this.power = Math.max(0.0, power);
            this.upwardLift = Math.max(0.0, upwardLift);
            this.staminaCost = Math.max(0, staminaCost);
            this.iFrameTicks = Math.max(0, iFrameTicks);
            this.cooldownTicks = Math.max(1, cooldownTicks);
        }

        public Vec3 getDirection() {
            return direction;
        }

        public boolean isOnGround() {
            return onGround;
        }

        public boolean isInWater() {
            return inWater;
        }

        public boolean isSwimming() {
            return swimming;
        }

        public double getPower() {
            return power;
        }

        public void setPower(double power) {
            this.power = Math.max(0.0, power);
        }

        public double getUpwardLift() {
            return upwardLift;
        }

        public void setUpwardLift(double upwardLift) {
            this.upwardLift = Math.max(0.0, upwardLift);
        }

        public int getStaminaCost() {
            return staminaCost;
        }

        public void setStaminaCost(int staminaCost) {
            this.staminaCost = Math.max(0, staminaCost);
        }

        public int getIFrameTicks() {
            return iFrameTicks;
        }

        public void setIFrameTicks(int iFrameTicks) {
            this.iFrameTicks = Math.max(0, iFrameTicks);
        }

        public int getCooldownTicks() {
            return cooldownTicks;
        }

        public void setCooldownTicks(int cooldownTicks) {
            this.cooldownTicks = Math.max(1, cooldownTicks);
        }
    }

    /**
     * Fired on the server right after a dodge impulse and player state have been applied.
     */
    public static class Post extends DodgeEvent {
        private final Vec3 direction;
        private final boolean onGround;
        private final boolean inWater;
        private final boolean swimming;
        private final double appliedPower;
        private final int staminaSpent;
        private final int appliedIFrameTicks;
        private final int appliedCooldownTicks;

        /**
         * @deprecated Use the full constructor with direction, movement state, i-frames, and cooldown.
         */
        @Deprecated(forRemoval = true, since = "1.1.0")
        public Post(Player player, DodgeType dodgeType, double appliedPower, int staminaSpent) {
            this(player, dodgeType, Vec3.ZERO, true, false, false, appliedPower, staminaSpent, 0, 0);
        }

        public Post(
                Player player,
                DodgeType dodgeType,
                Vec3 direction,
                boolean onGround,
                boolean inWater,
                boolean swimming,
                double appliedPower,
                int staminaSpent,
                int appliedIFrameTicks,
                int appliedCooldownTicks
        ) {
            super(player, dodgeType);
            this.direction = direction;
            this.onGround = onGround;
            this.inWater = inWater;
            this.swimming = swimming;
            this.appliedPower = appliedPower;
            this.staminaSpent = staminaSpent;
            this.appliedIFrameTicks = appliedIFrameTicks;
            this.appliedCooldownTicks = appliedCooldownTicks;
        }

        public Vec3 getDirection() {
            return direction;
        }

        public boolean isOnGround() {
            return onGround;
        }

        public boolean isInWater() {
            return inWater;
        }

        public boolean isSwimming() {
            return swimming;
        }

        public double getAppliedPower() {
            return appliedPower;
        }

        public int getStaminaSpent() {
            return staminaSpent;
        }

        public int getAppliedIFrameTicks() {
            return appliedIFrameTicks;
        }

        public int getAppliedCooldownTicks() {
            return appliedCooldownTicks;
        }
    }

    /**
     * Fired on the server when incoming damage is evaded during dodge invincibility frames.
     * Canceling this event cancels only the Perfect Dodge reward (stamina refund, speed boost,
     * sound, particles, and stat), not the damage evasion itself. While canceled, the dodge
     * is not marked as rewarded, so a subsequent hit during remaining i-frames may trigger it again.
     */
    public static class Perfect extends DodgeEvent implements ICancellableEvent {
        private static final int DEFAULT_SPEED_TICKS = 30;

        private final DamageSource damageSource;
        private final float evadedDamage;
        private int staminaRefund;
        private boolean grantSpeedBoost;
        private int speedDurationTicks;
        private int speedAmplifier;

        /**
         * @deprecated Use the full constructor with speedDurationTicks and speedAmplifier.
         */
        @Deprecated(forRemoval = true, since = "1.1.0")
        public Perfect(
                Player player,
                DodgeType dodgeType,
                DamageSource damageSource,
                float evadedDamage,
                int staminaRefund,
                boolean grantSpeedBoost
        ) {
            this(
                    player,
                    dodgeType,
                    damageSource,
                    evadedDamage,
                    staminaRefund,
                    grantSpeedBoost,
                    grantSpeedBoost ? DEFAULT_SPEED_TICKS : 0,
                    0
            );
        }

        public Perfect(
                Player player,
                DodgeType dodgeType,
                DamageSource damageSource,
                float evadedDamage,
                int staminaRefund,
                boolean grantSpeedBoost,
                int speedDurationTicks,
                int speedAmplifier
        ) {
            super(player, dodgeType);
            this.damageSource = damageSource;
            this.evadedDamage = evadedDamage;
            this.staminaRefund = Math.max(0, staminaRefund);
            this.grantSpeedBoost = grantSpeedBoost;
            this.speedDurationTicks = Math.max(0, speedDurationTicks);
            this.speedAmplifier = Math.clamp(speedAmplifier, 0, 255);
        }

        public DamageSource getDamageSource() {
            return damageSource;
        }

        public float getEvadedDamage() {
            return evadedDamage;
        }

        public int getStaminaRefund() {
            return staminaRefund;
        }

        public void setStaminaRefund(int staminaRefund) {
            this.staminaRefund = Math.max(0, staminaRefund);
        }

        public boolean shouldGrantSpeedBoost() {
            return grantSpeedBoost;
        }

        public void setGrantSpeedBoost(boolean grantSpeedBoost) {
            this.grantSpeedBoost = grantSpeedBoost;
            if (grantSpeedBoost && this.speedDurationTicks <= 0) {
                this.speedDurationTicks = DEFAULT_SPEED_TICKS;
            }
        }

        public int getSpeedDurationTicks() {
            return speedDurationTicks;
        }

        public void setSpeedDurationTicks(int speedDurationTicks) {
            this.speedDurationTicks = Math.max(0, speedDurationTicks);
            this.grantSpeedBoost = this.speedDurationTicks > 0;
        }

        public int getSpeedAmplifier() {
            return speedAmplifier;
        }

        public void setSpeedAmplifier(int speedAmplifier) {
            this.speedAmplifier = Math.clamp(speedAmplifier, 0, 255);
        }
    }
}