package com.entityexep.entitys_dodge;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    private Config() {
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue DODGE_POWER;
    public static final ModConfigSpec.DoubleValue ROLL_FORWARD_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue DODGE_UPWARD_LIFT;
    public static final ModConfigSpec.DoubleValue COOLDOWN_SECONDS;
    public static final ModConfigSpec.BooleanValue ALLOW_IN_AIR;
    public static final ModConfigSpec.DoubleValue AIR_DODGE_MULTIPLIER;
    public static final ModConfigSpec.BooleanValue ALLOW_IN_WATER;
    public static final ModConfigSpec.DoubleValue WATER_DODGE_MULTIPLIER;
    public static final ModConfigSpec.BooleanValue BACKSTEP_WHEN_STILL;
    public static final ModConfigSpec.BooleanValue ALLOW_WHILE_USING_ITEM;

    public static final ModConfigSpec.IntValue MAX_STAMINA_CHARGES;
    public static final ModConfigSpec.DoubleValue STAMINA_REGEN_SECONDS;
    public static final ModConfigSpec.DoubleValue STAMINA_REGEN_DELAY_SECONDS;
    public static final ModConfigSpec.DoubleValue EXHAUSTED_REGEN_DELAY_SECONDS;
    public static final ModConfigSpec.BooleanValue RESET_REGEN_ON_DODGE;
    public static final ModConfigSpec.BooleanValue INFINITE_STAMINA_IN_CREATIVE;

    public static final ModConfigSpec.BooleanValue ENABLE_HUNGER_PENALTY;
    public static final ModConfigSpec.IntValue WEAK_DODGE_HUNGER_THRESHOLD;
    public static final ModConfigSpec.DoubleValue WEAK_DODGE_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue WEAK_DODGE_REGEN_MULTIPLIER;
    public static final ModConfigSpec.IntValue BLOCK_DODGE_HUNGER_THRESHOLD;
    public static final ModConfigSpec.BooleanValue ENABLE_ARMOR_WEIGHT;
    public static final ModConfigSpec.DoubleValue ARMOR_POWER_PENALTY_MAX;
    public static final ModConfigSpec.DoubleValue ARMOR_REGEN_PENALTY_MAX;

    public static final ModConfigSpec.DoubleValue IFRAME_SECONDS;
    public static final ModConfigSpec.BooleanValue ENABLE_PERFECT_DODGE;
    public static final ModConfigSpec.IntValue PERFECT_DODGE_STAMINA_REFUND;
    public static final ModConfigSpec.DoubleValue PERFECT_DODGE_SPEED_SECONDS;

    static {
        BUILDER.push("dodge");
        DODGE_POWER = BUILDER
                .comment("Base horizontal speed impulse of a dash or dodge.")
                .defineInRange("dodgePower", 1.15, 0.2, 3.0);
        ROLL_FORWARD_MULTIPLIER = BUILDER
                .comment("Speed multiplier when performing a forward roll.")
                .defineInRange("rollForwardMultiplier", 1.10, 0.5, 2.0);
        DODGE_UPWARD_LIFT = BUILDER
                .comment("Tiny upward lift on ground to clear initial block friction without a high hop.")
                .defineInRange("dodgeUpwardLift", 0.10, 0.0, 1.0);
        COOLDOWN_SECONDS = BUILDER
                .comment("Minimum time between dash/dodge starts, in seconds.")
                .defineInRange("cooldownSeconds", 1.15, 0.05, 10.0);
        ALLOW_IN_AIR = BUILDER
                .comment("Allow dashing/dodging while airborne.")
                .define("allowInAir", true);
        AIR_DODGE_MULTIPLIER = BUILDER
                .comment("Force multiplier when dodging mid-air (lower than 1.0 because air has less drag than ground).")
                .defineInRange("airDodgeMultiplier", 0.45, 0.1, 2.0);
        ALLOW_IN_WATER = BUILDER
                .comment("Allow dashing/dodging while in water.")
                .define("allowInWater", true);
        WATER_DODGE_MULTIPLIER = BUILDER
                .comment("Force multiplier when dodging in water.")
                .defineInRange("waterDodgeMultiplier", 0.80, 0.1, 2.0);
        BACKSTEP_WHEN_STILL = BUILDER
                .comment("Backstep if no movement key is pressed.")
                .define("backstepWhenStill", true);
        ALLOW_WHILE_USING_ITEM = BUILDER
                .comment("Allow dashing/dodging while actively using an item (eating, drawing a bow, or blocking with a shield).")
                .define("allowWhileUsingItem", false);
        BUILDER.pop();

        BUILDER.push("stamina");
        MAX_STAMINA_CHARGES = BUILDER
                .comment("Maximum number of dodge stamina arrows.")
                .defineInRange("maxStaminaCharges", 3, 1, 10);
        STAMINA_REGEN_SECONDS = BUILDER
                .comment("Time in seconds to recharge one stamina arrow.")
                .defineInRange("staminaRegenSeconds", 1.75, 0.25, 15.0);
        STAMINA_REGEN_DELAY_SECONDS = BUILDER
                .comment("Brief pause in seconds after dodging before stamina resumes recharging.")
                .defineInRange("staminaRegenDelaySeconds", 0.60, 0.0, 5.0);
        EXHAUSTED_REGEN_DELAY_SECONDS = BUILDER
                .comment("Longer pause in seconds before stamina starts recharging after spending your last charge (0 disables extra penalty).")
                .defineInRange("exhaustedRegenDelaySeconds", 1.50, 0.0, 10.0);
        RESET_REGEN_ON_DODGE = BUILDER
                .comment("If true, dodging resets current partial arrow recharge progress back to 0.")
                .define("resetRegenOnDodge", false);
        INFINITE_STAMINA_IN_CREATIVE = BUILDER
                .comment("If true, dodging in Creative mode does not consume stamina.")
                .define("infiniteStaminaInCreative", false);
        BUILDER.pop();

        BUILDER.push("survival");
        ENABLE_HUNGER_PENALTY = BUILDER
                .comment("Reduce dash speed, slow stamina regen, or block dodging when food level is low.")
                .define("enableHungerPenalty", true);
        WEAK_DODGE_HUNGER_THRESHOLD = BUILDER
                .comment("Food points at or below which dodges become weaker and regen slows down (6 = 3 drumsticks).")
                .defineInRange("weakDodgeHungerThreshold", 6, 0, 20);
        WEAK_DODGE_MULTIPLIER = BUILDER
                .comment("Dash/dodge power multiplier when hungry.")
                .defineInRange("weakDodgeMultiplier", 0.65, 0.1, 1.0);
        WEAK_DODGE_REGEN_MULTIPLIER = BUILDER
                .comment("Stamina regeneration time multiplier when hungry (1.75 = 75% slower recharge).")
                .defineInRange("weakDodgeRegenMultiplier", 1.75, 1.0, 4.0);
        BLOCK_DODGE_HUNGER_THRESHOLD = BUILDER
                .comment("Food points at or below which dashing/dodging is completely disabled.")
                .defineInRange("blockDodgeHungerThreshold", 0, 0, 20);
        ENABLE_ARMOR_WEIGHT = BUILDER
                .comment("Total armor points slightly reduce dash speed and slow stamina recharge.")
                .define("enableArmorWeight", true);
        ARMOR_POWER_PENALTY_MAX = BUILDER
                .comment("Maximum dash speed reduction at 20+ armor points (0.20 = 20% shorter).")
                .defineInRange("armorPowerPenaltyMax", 0.20, 0.0, 0.75);
        ARMOR_REGEN_PENALTY_MAX = BUILDER
                .comment("Maximum stamina recharge slowdown at 20+ armor points (0.30 = 30% slower).")
                .defineInRange("armorRegenPenaltyMax", 0.30, 0.0, 2.0);
        BUILDER.pop();

        BUILDER.push("perfect_dodge");
        IFRAME_SECONDS = BUILDER
                .comment("Invincibility duration during a dodge, in seconds (0 disables i-frames).")
                .defineInRange("iFrameSeconds", 0.35, 0.0, 2.0);
        ENABLE_PERFECT_DODGE = BUILDER
                .comment("Reward evading an attack during invincibility frames.")
                .define("enablePerfectDodge", true);
        PERFECT_DODGE_STAMINA_REFUND = BUILDER
                .comment("Stamina arrows refunded on a Perfect Dodge.")
                .defineInRange("perfectDodgeStaminaRefund", 1, 0, 10);
        PERFECT_DODGE_SPEED_SECONDS = BUILDER
                .comment("Brief Speed I boost duration in seconds on a Perfect Dodge (0 disables).")
                .defineInRange("perfectDodgeSpeedSeconds", 1.5, 0.0, 10.0);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    public static int secondsToTicks(double seconds) {
        return Math.max(0, (int) Math.round(seconds * 20.0));
    }

    public static int getCooldownTicks() {
        return Math.max(1, secondsToTicks(COOLDOWN_SECONDS.get()));
    }

    public static int getIFrameTicks() {
        return secondsToTicks(IFRAME_SECONDS.get());
    }

    public static int getStaminaRegenDelayTicks() {
        return secondsToTicks(STAMINA_REGEN_DELAY_SECONDS.get());
    }

    public static int getExhaustedRegenDelayTicks() {
        return secondsToTicks(EXHAUSTED_REGEN_DELAY_SECONDS.get());
    }

    public static int getBaseStaminaRegenTicks() {
        return Math.max(1, secondsToTicks(STAMINA_REGEN_SECONDS.get()));
    }
}