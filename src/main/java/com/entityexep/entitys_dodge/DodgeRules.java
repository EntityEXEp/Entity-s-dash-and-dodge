package com.entityexep.entitys_dodge;

import com.entityexep.entitys_dodge.api.DodgeType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class DodgeRules {
    public static final int COYOTE_TIME_TICKS = 2;

    private DodgeRules() {
    }

    public record DodgeContext(boolean onGround, boolean inWater, boolean swimming) {
    }

    public static boolean isEffectivelyOnGround(Player player, int coyoteTicks) {
        return player.onGround() || (!player.isInWater() && coyoteTicks > 0);
    }

    public static boolean canDodgeInState(Player player, Config.Snapshot settings) {
        boolean inSwimLeap = player.getData(DodgeAttachments.SWIM_POSE_TICKS) > 0;
        int coyoteTicks = player.getData(DodgeAttachments.COYOTE_TICKS);
        return canDodgeInState(player, settings, inSwimLeap, coyoteTicks);
    }

    public static boolean canDodgeInState(Player player, Config.Snapshot settings, boolean inSwimLeap) {
        int coyoteTicks = player.getData(DodgeAttachments.COYOTE_TICKS);
        return canDodgeInState(player, settings, inSwimLeap, coyoteTicks);
    }

    public static boolean canDodgeInState(
            Player player,
            Config.Snapshot settings,
            boolean inSwimLeap,
            int coyoteTicks
    ) {
        if (!player.isAlive()
                || player.isSpectator()
                || player.isPassenger()
                || player.isSleeping()
                || player.getAbilities().flying
                || player.isFallFlying()
                || player.isAutoSpinAttack()
                || player.onClimbable()
                || player.isInLava()) {
            return false;
        }
        if (!inSwimLeap && player.isVisuallyCrawling()) {
            return false;
        }
        if (!settings.allowWhileUsingItem() && player.isUsingItem()) {
            return false;
        }
        if (!settings.allowWhileSneaking() && player.isShiftKeyDown()) {
            return false;
        }

        boolean inWater = player.isInWater();
        if (inWater) {
            if (!settings.allowInWater()) {
                return false;
            }
        } else if (!isEffectivelyOnGround(player, coyoteTicks) && !settings.allowInAir()) {
            return false;
        }

        return !isBlockedByHunger(player, settings);
    }

    public static boolean isBlockedByHunger(Player player, Config.Snapshot settings) {
        if (player.isCreative() || !settings.enableHungerPenalty()) {
            return false;
        }
        return player.getFoodData().getFoodLevel() <= settings.blockDodgeHungerThreshold();
    }

    public static boolean isWeakByHunger(Player player, Config.Snapshot settings) {
        if (player.isCreative() || !settings.enableHungerPenalty()) {
            return false;
        }
        return player.getFoodData().getFoodLevel() <= settings.weakDodgeHungerThreshold();
    }

    public static double computeArmorFactor(Player player) {
        return computeArmorFactor(player, 0.5);
    }

    public static double computeArmorFactor(Player player, Config.Snapshot settings) {
        return computeArmorFactor(player, settings.armorToughnessWeight());
    }

    static double computeArmorFactor(double armor, double toughness, double toughnessWeight) {
        double safeArmor = nonNegativeFinite(armor);
        double safeToughness = nonNegativeFinite(toughness);
        double safeWeight = nonNegativeFinite(toughnessWeight);
        double denominator = 20.0 + 12.0 * safeWeight;
        return Mth.clamp((safeArmor + safeToughness * safeWeight) / denominator, 0.0, 1.0);
    }

    private static double computeArmorFactor(Player player, double toughnessWeight) {
        return computeArmorFactor(
                player.getArmorValue(),
                player.getAttributeValue(Attributes.ARMOR_TOUGHNESS),
                toughnessWeight
        );
    }

    public static int computeMaxStaminaCharges(Player player, Config.Snapshot settings) {
        return Math.max(1, (int) Math.round(DodgeAttributes.getMaxStamina(player, settings.maxStaminaCharges())));
    }

    public static int computeCooldownTicks(Player player, Config.Snapshot settings) {
        double seconds = settings.cooldownSeconds() * DodgeAttributes.getCooldownMultiplier(player);
        return Math.max(1, Config.secondsToTicks(seconds));
    }

    public static int computeIFrameTicks(Player player, Config.Snapshot settings) {
        double seconds = DodgeAttributes.getIFrameSeconds(player, settings.iFrameSeconds());
        return Config.secondsToTicks(seconds);
    }

    public static int computeEffectiveRegenTicks(Player player, Config.Snapshot settings) {
        double speedMultiplier = DodgeAttributes.getRegenSpeedMultiplier(player);
        double armorFactor = settings.enableArmorWeight() ? computeArmorFactor(player, settings) : 0.0;
        return computeEffectiveRegenTicks(settings, speedMultiplier, armorFactor, isWeakByHunger(player, settings));
    }

    static int computeEffectiveRegenTicks(
            Config.Snapshot settings,
            double speedMultiplier,
            double armorFactor,
            boolean weakByHunger
    ) {
        double safeSpeed = Double.isFinite(speedMultiplier) ? Math.max(0.1, speedMultiplier) : 1.0;
        double regenSeconds = settings.staminaRegenSeconds() / safeSpeed;
        double ticks = Math.max(1.0, regenSeconds * 20.0);

        if (settings.enableArmorWeight()) {
            double safeArmorFactor = Double.isFinite(armorFactor) ? Mth.clamp(armorFactor, 0.0, 1.0) : 0.0;
            ticks *= 1.0 + safeArmorFactor * settings.armorRegenPenaltyMax();
        }
        if (weakByHunger) {
            ticks *= settings.weakDodgeRegenPenalty();
        }
        return Math.max(1, (int) Math.round(ticks));
    }

    public static double computeDodgePower(
            Player player,
            Config.Snapshot settings,
            DodgeType dodgeType,
            boolean onGround,
            boolean inWater
    ) {
        double basePower = DodgeAttributes.getDodgePower(player, settings.dodgePower());
        double armorFactor = settings.enableArmorWeight() ? computeArmorFactor(player, settings) : 0.0;
        return computeDodgePower(
                basePower,
                settings,
                dodgeType,
                onGround,
                inWater,
                armorFactor,
                isWeakByHunger(player, settings)
        );
    }

    static double computeDodgePower(
            double basePower,
            Config.Snapshot settings,
            DodgeType dodgeType,
            boolean onGround,
            boolean inWater,
            double armorFactor,
            boolean weakByHunger
    ) {
        double power = nonNegativeFinite(basePower);
        if (dodgeType.isForwardRoll()) {
            power *= settings.rollForwardMultiplier();
        }
        if (inWater) {
            power *= settings.waterDodgeMultiplier();
        } else if (!onGround) {
            power *= settings.airDodgeMultiplier();
        }
        if (weakByHunger) {
            power *= settings.weakDodgeMultiplier();
        }
        if (settings.enableArmorWeight()) {
            double safeArmorFactor = Double.isFinite(armorFactor) ? Mth.clamp(armorFactor, 0.0, 1.0) : 0.0;
            power *= 1.0 - safeArmorFactor * settings.armorPowerPenaltyMax();
        }
        return nonNegativeFinite(power);
    }

    private static double nonNegativeFinite(double value) {
        return Double.isFinite(value) ? Math.max(0.0, value) : 0.0;
    }

    public static Vec3 resolveDodgeDirection(
            float yawDeg,
            float pitchDeg,
            int fwd,
            int str,
            boolean use3DSwim
    ) {
        float yawRad = yawDeg * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yawRad);
        double cos = Mth.cos(yawRad);

        if (use3DSwim) {
            Vec3 look = Vec3.directionFromRotation(pitchDeg, yawDeg);
            Vec3 combined = look.scale(fwd).add(cos * str, 0.0, sin * str);
            if (combined.lengthSqr() < 1.0E-6) {
                return null;
            }
            return combined.normalize();
        }

        double dirX = str * cos - fwd * sin;
        double dirZ = fwd * cos + str * sin;

        Vec3 horiz = new Vec3(dirX, 0.0, dirZ);
        if (horiz.lengthSqr() < 1.0E-6) {
            return null;
        }
        return horiz.normalize();
    }

    public static void applyDodgeMotion(
            Player player,
            Vec3 direction,
            double power,
            double upwardLift,
            Config.Snapshot settings,
            DodgeContext context
    ) {
        if (settings.stopUsingItemOnDodge() && player.isUsingItem()) {
            player.stopUsingItem();
        }

        double currentY = player.getDeltaMovement().y;
        double vy;
        if (context.inWater() && context.swimming()) {
            vy = direction.y * power;
        } else if (context.onGround()) {
            vy = Math.max(currentY, upwardLift);
        } else if (!context.inWater() && currentY < 0.0 && settings.airDodgeFallDampening() > 0.0) {
            vy = currentY * (1.0 - Mth.clamp(settings.airDodgeFallDampening(), 0.0, 1.0));
        } else {
            vy = currentY;
        }

        player.setDeltaMovement(direction.x * power, vy, direction.z * power);
        if (context.onGround()) {
            player.resetFallDistance();
        } else if (!player.level().isClientSide()
                && !context.inWater()
                && player.getKnownMovement().y < 0.0 // ServerPlayer updates knownMovement, not deltaMovement
                && player.fallDistance > 0.0F
                && settings.airDodgeFallDampening() > 0.0
                && settings.airDodgeFallDistanceReduction() > 0.0) {
            player.fallDistance = Math.max(
                    0.0F,
                    player.fallDistance - (float) settings.airDodgeFallDistanceReduction()
            );
        }
    }
}