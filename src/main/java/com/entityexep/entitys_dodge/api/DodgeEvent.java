package com.entityexep.entitys_dodge.api;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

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
     * Fired on the server before a dodge is executed.
     * Cancel this event to prevent the dodge, or adjust its power, stamina cost, and i-frames.
     */
    public static class Pre extends DodgeEvent implements ICancellableEvent {
        private double power;
        private int staminaCost;
        private int iFrameTicks;

        public Pre(Player player, DodgeType dodgeType, double power, int staminaCost, int iFrameTicks) {
            super(player, dodgeType);
            this.power = power;
            this.staminaCost = staminaCost;
            this.iFrameTicks = iFrameTicks;
        }

        public double getPower() {
            return power;
        }

        public void setPower(double power) {
            this.power = Math.max(0.0, power);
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
    }

    /**
     * Fired on the server right after a dodge impulse has been applied.
     */
    public static class Post extends DodgeEvent {
        private final double appliedPower;
        private final int staminaSpent;

        public Post(Player player, DodgeType dodgeType, double appliedPower, int staminaSpent) {
            super(player, dodgeType);
            this.appliedPower = appliedPower;
            this.staminaSpent = staminaSpent;
        }

        public double getAppliedPower() {
            return appliedPower;
        }

        public int getStaminaSpent() {
            return staminaSpent;
        }
    }

    /**
     * Fired on the server when incoming damage is evaded during dodge invincibility frames.
     */
    public static class Perfect extends DodgeEvent implements ICancellableEvent {
        private final DamageSource damageSource;
        private final float evadedDamage;
        private int staminaRefund;
        private boolean grantSpeedBoost;

        public Perfect(
                Player player,
                DodgeType dodgeType,
                DamageSource damageSource,
                float evadedDamage,
                int staminaRefund,
                boolean grantSpeedBoost
        ) {
            super(player, dodgeType);
            this.damageSource = damageSource;
            this.evadedDamage = evadedDamage;
            this.staminaRefund = staminaRefund;
            this.grantSpeedBoost = grantSpeedBoost;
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
        }
    }
}