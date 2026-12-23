package com.entityexep.entitys_dodge.api;

import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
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

    private static boolean isFiniteVec(Vec3 vec) {
        return vec != null
                && Double.isFinite(vec.x)
                && Double.isFinite(vec.y)
                && Double.isFinite(vec.z);
    }

    private static double sanitizeNonNegativeFinite(double value) {
        return Double.isFinite(value) ? Math.max(0.0, value) : 0.0;
    }

    public record Context(
            Vec3 direction,
            double upwardLift,
            int cooldownTicks,
            boolean onGround,
            boolean inWater,
            boolean swimming
    ) {
        public Context {
            direction = isFiniteVec(direction) ? direction : Vec3.ZERO;
            upwardLift = sanitizeNonNegativeFinite(upwardLift);
            cooldownTicks = Math.max(1, cooldownTicks);
        }
    }

    public record PerfectOptions(
            int staminaRefund,
            int speedBoostTicks,
            boolean grantSpeedBoost,
            boolean spawnParticles,
            boolean playSound
    ) {
    }

    /**
     * Fired on both client (before prediction/request) and server (before execution)
     * to check whether the player is currently allowed to initiate a dodge.
     */
    @SuppressWarnings("java:S110") // Inheriting from NeoForge's PlayerEvent already has 5 ancestors
    public static class CanDodge extends DodgeEvent implements ICancellableEvent {
        private final boolean onGround;
        private final boolean inWater;
        private final boolean swimming;
        private Component denyMessage;

        public CanDodge(Player player, DodgeType dodgeType, boolean onGround, boolean inWater, boolean swimming) {
            super(player, dodgeType);
            this.onGround = onGround;
            this.inWater = inWater;
            this.swimming = swimming;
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

        public boolean isClientSide() {
            return getEntity().level().isClientSide();
        }

        /**
         * Optional action-bar message shown to the player if the event is canceled.
         * May be null.
         */
        public Component getDenyMessage() {
            return denyMessage;
        }

        public void setDenyMessage(Component denyMessage) {
            this.denyMessage = denyMessage;
        }
    }

    /**
     * Fired on the server before a dodge is executed.
     * Cancel this event to prevent the dodge, or adjust its direction, power, upward lift,
     * stamina cost, cooldown, and i-frames. Note: setting {@code power <= 0.0} (or supplying
     * non-finite {@code power} or {@code upwardLift}) also rejects the dodge.
     */
    @SuppressWarnings("java:S110") // Inheriting from NeoForge's PlayerEvent already has 5 ancestors
    public static class Pre extends DodgeEvent implements ICancellableEvent {
        private Vec3 direction;
        private double power;
        private double upwardLift;
        private int staminaCost;
        private int iFrameTicks;
        private int cooldownTicks;
        private final boolean onGround;
        private final boolean inWater;
        private final boolean swimming;

        public Pre(Player player, DodgeType dodgeType, double power, int staminaCost, int iFrameTicks) {
            this(
                    player,
                    dodgeType,
                    new Context(Vec3.ZERO, 0.10, 25, player.onGround(), player.isInWater(), player.isSwimming()),
                    power,
                    staminaCost,
                    iFrameTicks
            );
        }

        public Pre(
                Player player,
                DodgeType dodgeType,
                Context context,
                double power,
                int staminaCost,
                int iFrameTicks
        ) {
            super(player, dodgeType);
            this.direction = context.direction();
            this.power = sanitizeNonNegativeFinite(power);
            this.upwardLift = sanitizeNonNegativeFinite(context.upwardLift());
            this.staminaCost = Math.max(0, staminaCost);
            this.iFrameTicks = Math.max(0, iFrameTicks);
            this.cooldownTicks = Math.max(1, context.cooldownTicks());
            this.onGround = context.onGround();
            this.inWater = context.inWater();
            this.swimming = context.swimming();
        }

        public Vec3 getDirection() {
            return direction;
        }

        public void setDirection(Vec3 direction) {
            if (isFiniteVec(direction) && direction.lengthSqr() >= 1.0E-6) {
                this.direction = direction.normalize();
            }
        }

        public double getPower() {
            return power;
        }

        public void setPower(double power) {
            if (Double.isFinite(power)) {
                this.power = Math.max(0.0, power);
            }
        }

        public double getUpwardLift() {
            return upwardLift;
        }

        public void setUpwardLift(double upwardLift) {
            if (Double.isFinite(upwardLift)) {
                this.upwardLift = Math.max(0.0, upwardLift);
            }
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

        public boolean isOnGround() {
            return onGround;
        }

        public boolean isInWater() {
            return inWater;
        }

        public boolean isSwimming() {
            return swimming;
        }
    }

    /**
     * Fired on the server right after a dodge has been accepted and applied.
     */
    @SuppressWarnings("java:S110") // Inheriting from NeoForge's PlayerEvent already has 5 ancestors
    public static class Post extends DodgeEvent {
        private final Vec3 direction;
        private final double appliedPower;
        private final double appliedUpwardLift;
        private final int staminaSpent;
        private final int appliedIFrameTicks;
        private final int appliedCooldownTicks;
        private final boolean onGround;
        private final boolean inWater;
        private final boolean swimming;

        public Post(Player player, DodgeType dodgeType, double appliedPower, int staminaSpent) {
            this(
                    player,
                    dodgeType,
                    new Context(Vec3.ZERO, 0.10, 25, player.onGround(), player.isInWater(), player.isSwimming()),
                    appliedPower,
                    staminaSpent,
                    0
            );
        }

        public Post(
                Player player,
                DodgeType dodgeType,
                Context context,
                double appliedPower,
                int staminaSpent,
                int appliedIFrameTicks
        ) {
            super(player, dodgeType);
            this.direction = context.direction();
            this.appliedPower = sanitizeNonNegativeFinite(appliedPower);
            this.appliedUpwardLift = sanitizeNonNegativeFinite(context.upwardLift());
            this.staminaSpent = Math.max(0, staminaSpent);
            this.appliedIFrameTicks = Math.max(0, appliedIFrameTicks);
            this.appliedCooldownTicks = context.cooldownTicks();
            this.onGround = context.onGround();
            this.inWater = context.inWater();
            this.swimming = context.swimming();
        }

        public Vec3 getDirection() {
            return direction;
        }

        public double getAppliedPower() {
            return appliedPower;
        }

        public double getAppliedUpwardLift() {
            return appliedUpwardLift;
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

        public boolean isOnGround() {
            return onGround;
        }

        public boolean isInWater() {
            return inWater;
        }

        public boolean isSwimming() {
            return swimming;
        }
    }

    /**
     * Fired on the server when incoming damage is evaded during dodge invincibility frames.
     * Canceling suppresses only the current reward and does not prevent a later hit within the
     * same i-frame window from firing {@code Perfect} again. Calling
     * {@link #setGrantSpeedBoost(boolean) setGrantSpeedBoost(true)} only takes effect when
     * {@code speedBoostTicks > 0}, and calling {@link #setGrantSpeedBoost(boolean) setGrantSpeedBoost(false)}
     * stays respected even if {@link #setSpeedBoostTicks(int)} is called afterward.
     */
    @SuppressWarnings("java:S110") // Inheriting from NeoForge's PlayerEvent already has 5 ancestors
    public static class Perfect extends DodgeEvent implements ICancellableEvent {
        private final DamageSource damageSource;
        private final float evadedDamage;
        private int staminaRefund;
        private int speedBoostTicks;
        private boolean grantSpeedBoost;
        private boolean speedBoostDisabledByListener;
        private boolean spawnParticles;
        private boolean playSound;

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
                    new PerfectOptions(staminaRefund, grantSpeedBoost ? 30 : 0, grantSpeedBoost, true, true)
            );
        }

        public Perfect(
                Player player,
                DodgeType dodgeType,
                DamageSource damageSource,
                float evadedDamage,
                PerfectOptions options
        ) {
            super(player, dodgeType);
            this.damageSource = damageSource;
            this.evadedDamage = evadedDamage;
            this.staminaRefund = Math.max(0, options.staminaRefund());
            this.speedBoostTicks = Math.max(0, options.speedBoostTicks());
            this.grantSpeedBoost = options.grantSpeedBoost() && this.speedBoostTicks > 0;
            this.speedBoostDisabledByListener = false;
            this.spawnParticles = options.spawnParticles();
            this.playSound = options.playSound();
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

        public int getSpeedBoostTicks() {
            return speedBoostTicks;
        }

        public void setSpeedBoostTicks(int speedBoostTicks) {
            this.speedBoostTicks = Math.max(0, speedBoostTicks);
            if (this.speedBoostTicks == 0) {
                this.grantSpeedBoost = false;
            } else if (!this.speedBoostDisabledByListener) {
                this.grantSpeedBoost = true;
            }
        }

        public boolean shouldGrantSpeedBoost() {
            return grantSpeedBoost && speedBoostTicks > 0;
        }

        public void setGrantSpeedBoost(boolean grantSpeedBoost) {
            this.grantSpeedBoost = grantSpeedBoost;
            this.speedBoostDisabledByListener = !grantSpeedBoost;
        }

        public boolean shouldSpawnParticles() {
            return spawnParticles;
        }

        public void setSpawnParticles(boolean spawnParticles) {
            this.spawnParticles = spawnParticles;
        }

        public boolean shouldPlaySound() {
            return playSound;
        }

        public void setPlaySound(boolean playSound) {
            this.playSound = playSound;
        }
    }
}