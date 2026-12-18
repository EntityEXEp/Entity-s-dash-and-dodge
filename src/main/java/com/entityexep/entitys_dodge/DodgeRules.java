package com.entityexep.entitys_dodge;

import com.entityexep.entitys_dodge.api.DodgeType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class DodgeRules {
    private DodgeRules() {
    }

    public record DodgeContext(boolean onGround, boolean inWater, boolean swimming) {
    }

    public static boolean canDodgeInState(Player player, Config.Snapshot settings) {
        boolean inSwimLeap = player.getData(DodgeAttachments.SWIM_POSE_TICKS) > 0;
        return canDodgeInState(player, settings, inSwimLeap);
    }

    public static boolean canDodgeInState(Player player, Config.Snapshot settings, boolean inSwimLeap) {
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
        } else if (!player.onGround() && !settings.allowInAir()) {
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
        return Math.min(1.0, Math.max(0, player.getArmorValue()) / 20.0);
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
        double regenSeconds = settings.staminaRegenSeconds() / speedMultiplier;
        double ticks = Math.max(1.0, regenSeconds * 20.0);

        if (settings.enableArmorWeight()) {
            ticks *= 1.0 + computeArmorFactor(player) * settings.armorRegenPenaltyMax();
        }
        if (isWeakByHunger(player, settings)) {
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
        double power = DodgeAttributes.getDodgePower(player, settings.dodgePower());
        if (dodgeType.isForwardRoll()) {
            power *= settings.rollForwardMultiplier();
        }
        if (inWater) {
            power *= settings.waterDodgeMultiplier();
        } else if (!onGround) {
            power *= settings.airDodgeMultiplier();
        }
        if (isWeakByHunger(player, settings)) {
            power *= settings.weakDodgeMultiplier();
        }
        if (settings.enableArmorWeight()) {
            power *= 1.0 - computeArmorFactor(player) * settings.armorPowerPenaltyMax();
        }
        return Math.max(0.0, power);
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
        } else if (currentY < 0.0 && settings.airDodgeFallDampening() > 0.0) {
            vy = currentY * (1.0 - Mth.clamp(settings.airDodgeFallDampening(), 0.0, 1.0));
        } else {
            vy = currentY;
        }

        player.setDeltaMovement(direction.x * power, vy, direction.z * power);
        if (context.onGround()) {
            player.resetFallDistance();
        }
    }
}