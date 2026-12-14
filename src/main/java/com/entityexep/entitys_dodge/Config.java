package com.entityexep.entitys_dodge;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue DODGE_POWER = BUILDER
            .comment("Horizontal speed impulse of a dodge.")
            .defineInRange("dodgePower", 1.1, 0.2, 3.0);

    public static final ModConfigSpec.DoubleValue DODGE_UPWARD_LIFT = BUILDER
            .comment("Small upward hop on ground so friction does not stop the dodge.")
            .defineInRange("dodgeUpwardLift", 0.22, 0.0, 1.0);

    public static final ModConfigSpec.IntValue IFRAME_TICKS = BUILDER
            .comment("Invincibility frames duration in ticks (20 ticks = 1 second). Set 0 to disable.")
            .defineInRange("iFrameTicks", 7, 0, 40);

    public static final ModConfigSpec.IntValue COOLDOWN_TICKS = BUILDER
            .comment("Cooldown between dodges in ticks (20 ticks = 1 second).")
            .defineInRange("cooldownTicks", 18, 1, 200);

    public static final ModConfigSpec.BooleanValue ALLOW_IN_AIR = BUILDER
            .comment("Allow dodging while airborne.")
            .define("allowInAir", true);

    public static final ModConfigSpec.DoubleValue AIR_DODGE_MULTIPLIER = BUILDER
            .comment("Force multiplier when dodging mid-air.")
            .defineInRange("airDodgeMultiplier", 0.75, 0.1, 2.0);

    public static final ModConfigSpec.BooleanValue BACKSTEP_WHEN_STILL = BUILDER
            .comment("Dodge backward if no movement key is pressed.")
            .define("backstepWhenStill", true);

    static final ModConfigSpec SPEC = BUILDER.build();
}