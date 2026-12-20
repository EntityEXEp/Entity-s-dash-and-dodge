package com.entityexep.entitys_dodge;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final String KEY_PREFIX = EntitysDodge.MODID + ".configuration.";

    private Config() {
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue DODGE_POWER;
    public static final ModConfigSpec.DoubleValue ROLL_FORWARD_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue DODGE_UPWARD_LIFT;
    public static final ModConfigSpec.DoubleValue COOLDOWN_SECONDS;
    public static final ModConfigSpec.BooleanValue ALLOW_IN_AIR;
    public static final ModConfigSpec.DoubleValue AIR_DODGE_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue AIR_DODGE_FALL_DAMPENING;
    public static final ModConfigSpec.DoubleValue AIR_DODGE_FALL_DISTANCE_REDUCTION;
    public static final ModConfigSpec.BooleanValue ALLOW_IN_WATER;
    public static final ModConfigSpec.DoubleValue WATER_DODGE_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue SWIM_LEAP_POSE_SECONDS;
    public static final ModConfigSpec.DoubleValue SWIM_LEAP_GRAVITY_SCALE;
    public static final ModConfigSpec.BooleanValue BACKSTEP_WHEN_STILL;
    public static final ModConfigSpec.BooleanValue ALLOW_WHILE_USING_ITEM;
    public static final ModConfigSpec.BooleanValue STOP_USING_ITEM_ON_DODGE;
    public static final ModConfigSpec.BooleanValue ALLOW_WHILE_SNEAKING;
    public static final ModConfigSpec.BooleanValue ALLOW_HYBRID_PREDICTION;

    public static final ModConfigSpec.IntValue MAX_STAMINA_CHARGES;
    public static final ModConfigSpec.DoubleValue STAMINA_REGEN_SECONDS;
    public static final ModConfigSpec.DoubleValue STAMINA_REGEN_DELAY_SECONDS;
    public static final ModConfigSpec.DoubleValue DEPLETED_REGEN_DELAY_SECONDS;
    public static final ModConfigSpec.BooleanValue RESET_REGEN_ON_DODGE;
    public static final ModConfigSpec.BooleanValue INFINITE_STAMINA_IN_CREATIVE;

    public static final ModConfigSpec.BooleanValue ENABLE_HUNGER_PENALTY;
    public static final ModConfigSpec.IntValue WEAK_DODGE_HUNGER_THRESHOLD;
    public static final ModConfigSpec.DoubleValue WEAK_DODGE_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue WEAK_DODGE_REGEN_PENALTY;
    public static final ModConfigSpec.IntValue BLOCK_DODGE_HUNGER_THRESHOLD;
    public static final ModConfigSpec.DoubleValue DODGE_EXHAUSTION;
    public static final ModConfigSpec.BooleanValue ENABLE_ARMOR_WEIGHT;
    public static final ModConfigSpec.DoubleValue ARMOR_TOUGHNESS_WEIGHT;
    public static final ModConfigSpec.DoubleValue ARMOR_POWER_PENALTY_MAX;
    public static final ModConfigSpec.DoubleValue ARMOR_REGEN_PENALTY_MAX;

    public static final ModConfigSpec.DoubleValue IFRAME_SECONDS;
    public static final ModConfigSpec.BooleanValue ENABLE_PERFECT_DODGE;
    public static final ModConfigSpec.IntValue PERFECT_DODGE_STAMINA_REFUND;
    public static final ModConfigSpec.DoubleValue PERFECT_DODGE_SPEED_SECONDS;
    public static final ModConfigSpec.BooleanValue PERFECT_DODGE_PARTICLES;
    public static final ModConfigSpec.BooleanValue PERFECT_DODGE_SOUND;

    static {
        BUILDER.push("dodge");
        DODGE_POWER = BUILDER
                .comment("Base horizontal speed impulse of a dodge.")
                .translation(KEY_PREFIX + "dodgePower")
                .defineInRange("dodgePower", 1.15, 0.2, 3.0);
        ROLL_FORWARD_MULTIPLIER = BUILDER
                .comment("Speed multiplier when performing a forward roll.")
                .translation(KEY_PREFIX + "rollForwardMultiplier")
                .defineInRange("rollForwardMultiplier", 1.10, 0.5, 2.0);
        DODGE_UPWARD_LIFT = BUILDER
                .comment("Tiny upward lift on ground to clear initial block friction without a high hop.")
                .translation(KEY_PREFIX + "dodgeUpwardLift")
                .defineInRange("dodgeUpwardLift", 0.10, 0.0, 1.0);
        COOLDOWN_SECONDS = BUILDER
                .comment("Minimum time between dodge starts, in seconds (includes dodge motion time).")
                .translation(KEY_PREFIX + "cooldownSeconds")
                .defineInRange("cooldownSeconds", 1.25, 0.05, 10.0);
        ALLOW_IN_AIR = BUILDER
                .comment("Allow dodging while airborne.")
                .translation(KEY_PREFIX + "allowInAir")
                .define("allowInAir", true);
        AIR_DODGE_MULTIPLIER = BUILDER
                .comment("Force multiplier when dodging mid-air (lower than 1.0 because air has less drag than ground).")
                .translation(KEY_PREFIX + "airDodgeMultiplier")
                .defineInRange("airDodgeMultiplier", 0.45, 0.1, 2.0);
        AIR_DODGE_FALL_DAMPENING = BUILDER
                .comment("Reduces downward falling speed when air-dodging (0.0 = no dampening, 1.0 = cancels fall speed). Fall damage reduction is controlled separately by airDodgeFallDistanceReduction.")
                .translation(KEY_PREFIX + "airDodgeFallDampening")
                .defineInRange("airDodgeFallDampening", 0.70, 0.0, 1.0);
        AIR_DODGE_FALL_DISTANCE_REDUCTION = BUILDER
                .comment("Blocks subtracted from accumulated server fallDistance when air-dodging while falling with airDodgeFallDampening > 0 (0.0 disables).")
                .translation(KEY_PREFIX + "airDodgeFallDistanceReduction")
                .defineInRange("airDodgeFallDistanceReduction", 3.0, 0.0, 12.0);
        ALLOW_IN_WATER = BUILDER
                .comment("Allow dodging while in water.")
                .translation(KEY_PREFIX + "allowInWater")
                .define("allowInWater", true);
        WATER_DODGE_MULTIPLIER = BUILDER
                .comment("Force multiplier when dodging in water.")
                .translation(KEY_PREFIX + "waterDodgeMultiplier")
                .defineInRange("waterDodgeMultiplier", 0.80, 0.1, 2.0);
        SWIM_LEAP_POSE_SECONDS = BUILDER
                .comment("Maximum time to keep dolphin-leap swimming posture while airborne after exiting water via a swim-dash (0 disables).")
                .translation(KEY_PREFIX + "swimLeapPoseSeconds")
                .defineInRange("swimLeapPoseSeconds", 1.50, 0.0, 3.0);
        SWIM_LEAP_GRAVITY_SCALE = BUILDER
                .comment("Gravity multiplier while airborne in a dolphin leap out of water (lower = smoother, floatier arc; 1.0 = vanilla gravity). Very low values may trigger strict server anti-cheat checks.")
                .translation(KEY_PREFIX + "swimLeapGravityScale")
                .defineInRange("swimLeapGravityScale", 0.62, 0.2, 1.0);
        BACKSTEP_WHEN_STILL = BUILDER
                .comment("Dodge backward if no movement key is pressed.")
                .translation(KEY_PREFIX + "backstepWhenStill")
                .define("backstepWhenStill", true);
        ALLOW_WHILE_USING_ITEM = BUILDER
                .comment("Allow dodging while eating, drinking, drawing a bow, or blocking with a shield.")
                .translation(KEY_PREFIX + "allowWhileUsingItem")
                .define("allowWhileUsingItem", false);
        STOP_USING_ITEM_ON_DODGE = BUILDER
                .comment("Interrupt active item usage (eating, bow, shield) if dodging while using an item is allowed.")
                .translation(KEY_PREFIX + "stopUsingItemOnDodge")
                .define("stopUsingItemOnDodge", true);
        ALLOW_WHILE_SNEAKING = BUILDER
                .comment("Allow dodging while sneaking/crouching.")
                .translation(KEY_PREFIX + "allowWhileSneaking")
                .define("allowWhileSneaking", false);
        ALLOW_HYBRID_PREDICTION = BUILDER
                .comment("Start dodge movement immediately on the client and reconcile with the server to reduce input lag in multiplayer.")
                .translation(KEY_PREFIX + "allowHybridPrediction")
                .define("allowHybridPrediction", true);
        BUILDER.pop();

        BUILDER.push("stamina");
        MAX_STAMINA_CHARGES = BUILDER
                .comment("Maximum base number of dodge stamina charges.")
                .translation(KEY_PREFIX + "maxStaminaCharges")
                .defineInRange("maxStaminaCharges", 3, 1, 10);
        STAMINA_REGEN_SECONDS = BUILDER
                .comment("Time in seconds to recharge one stamina charge.")
                .translation(KEY_PREFIX + "staminaRegenSeconds")
                .defineInRange("staminaRegenSeconds", 2.05, 0.25, 15.0);
        STAMINA_REGEN_DELAY_SECONDS = BUILDER
                .comment("Brief pause in seconds after dodging before stamina resumes recharging.")
                .translation(KEY_PREFIX + "staminaRegenDelaySeconds")
                .defineInRange("staminaRegenDelaySeconds", 0.55, 0.0, 5.0);
        DEPLETED_REGEN_DELAY_SECONDS = BUILDER
                .comment("Longer pause in seconds before stamina starts recharging after spending the very last charge (0 charges left).")
                .translation(KEY_PREFIX + "depletedRegenDelaySeconds")
                .defineInRange("depletedRegenDelaySeconds", 2.35, 0.0, 10.0);
        RESET_REGEN_ON_DODGE = BUILDER
                .comment("If true, dodging resets current partial charge recharge progress back to 0.")
                .translation(KEY_PREFIX + "resetRegenOnDodge")
                .define("resetRegenOnDodge", false);
        INFINITE_STAMINA_IN_CREATIVE = BUILDER
                .comment("If true, dodging in Creative mode does not consume stamina.")
                .translation(KEY_PREFIX + "infiniteStaminaInCreative")
                .define("infiniteStaminaInCreative", false);
        BUILDER.pop();

        BUILDER.push("survival");
        ENABLE_HUNGER_PENALTY = BUILDER
                .comment("Reduce dodge force or block dodging when food level is low.")
                .translation(KEY_PREFIX + "enableHungerPenalty")
                .define("enableHungerPenalty", true);
        WEAK_DODGE_HUNGER_THRESHOLD = BUILDER
                .comment("Food points at or below which dodges become weaker (6 = 3 drumsticks).")
                .translation(KEY_PREFIX + "weakDodgeHungerThreshold")
                .defineInRange("weakDodgeHungerThreshold", 6, 0, 20);
        WEAK_DODGE_MULTIPLIER = BUILDER
                .comment("Dodge power multiplier when hungry.")
                .translation(KEY_PREFIX + "weakDodgeMultiplier")
                .defineInRange("weakDodgeMultiplier", 0.65, 0.1, 1.0);
        WEAK_DODGE_REGEN_PENALTY = BUILDER
                .comment("Stamina recharge time multiplier when hungry (1.25 = 25% slower recharge).")
                .translation(KEY_PREFIX + "weakDodgeRegenPenalty")
                .defineInRange("weakDodgeRegenPenalty", 1.25, 1.0, 3.0);
        BLOCK_DODGE_HUNGER_THRESHOLD = BUILDER
                .comment("Food points at or below which dodging is completely disabled.")
                .translation(KEY_PREFIX + "blockDodgeHungerThreshold")
                .defineInRange("blockDodgeHungerThreshold", 0, 0, 20);
        DODGE_EXHAUSTION = BUILDER
                .comment("Food exhaustion added per dodge in Survival (4.0 = half-drumstick; 0.25 = 16 dodges per half-drumstick).")
                .translation(KEY_PREFIX + "dodgeExhaustion")
                .defineInRange("dodgeExhaustion", 0.25, 0.0, 4.0);
        ENABLE_ARMOR_WEIGHT = BUILDER
                .comment("Armor points and toughness slightly reduce dodge speed and slow stamina recharge.")
                .translation(KEY_PREFIX + "enableArmorWeight")
                .define("enableArmorWeight", true);
        ARMOR_TOUGHNESS_WEIGHT = BUILDER
                .comment("How strongly armor toughness contributes to armor weight: factor = clamp((armor + toughness * weight) / (20 + 12 * weight), 0, 1). Set 0.0 to ignore toughness.")
                .translation(KEY_PREFIX + "armorToughnessWeight")
                .defineInRange("armorToughnessWeight", 0.50, 0.0, 2.0);
        ARMOR_POWER_PENALTY_MAX = BUILDER
                .comment("Maximum dodge speed reduction at full armor weight (0.25 = 25% shorter; full Netherite at default weight).")
                .translation(KEY_PREFIX + "armorPowerPenaltyMax")
                .defineInRange("armorPowerPenaltyMax", 0.25, 0.0, 0.75);
        ARMOR_REGEN_PENALTY_MAX = BUILDER
                .comment("Maximum stamina recharge slowdown at full armor weight (0.40 = 40% slower; full Netherite at default weight).")
                .translation(KEY_PREFIX + "armorRegenPenaltyMax")
                .defineInRange("armorRegenPenaltyMax", 0.40, 0.0, 2.0);
        BUILDER.pop();

        BUILDER.push("perfect_dodge");
        IFRAME_SECONDS = BUILDER
                .comment("Invincibility duration during a dodge, in seconds (0 disables i-frames).")
                .translation(KEY_PREFIX + "iFrameSeconds")
                .defineInRange("iFrameSeconds", 0.35, 0.0, 2.0);
        ENABLE_PERFECT_DODGE = BUILDER
                .comment("Reward evading an attack during invincibility frames.")
                .translation(KEY_PREFIX + "enablePerfectDodge")
                .define("enablePerfectDodge", true);
        PERFECT_DODGE_STAMINA_REFUND = BUILDER
                .comment("Stamina charges refunded on a Perfect Dodge.")
                .translation(KEY_PREFIX + "perfectDodgeStaminaRefund")
                .defineInRange("perfectDodgeStaminaRefund", 1, 0, 10);
        PERFECT_DODGE_SPEED_SECONDS = BUILDER
                .comment("Brief Speed I boost duration in seconds on a Perfect Dodge (0 disables).")
                .translation(KEY_PREFIX + "perfectDodgeSpeedSeconds")
                .defineInRange("perfectDodgeSpeedSeconds", 1.5, 0.0, 10.0);
        PERFECT_DODGE_PARTICLES = BUILDER
                .comment("Spawn electric spark particles when triggering a Perfect Dodge.")
                .translation(KEY_PREFIX + "perfectDodgeParticles")
                .define("perfectDodgeParticles", true);
        PERFECT_DODGE_SOUND = BUILDER
                .comment("Play sound feedback when triggering a Perfect Dodge.")
                .translation(KEY_PREFIX + "perfectDodgeSound")
                .define("perfectDodgeSound", true);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    public static int secondsToTicks(double seconds) {
        return Math.max(0, (int) Math.round(seconds * 20.0));
    }

    private static <T> T getOrDefault(ModConfigSpec.ConfigValue<T> value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    public static int getCooldownTicks() {
        return Math.max(1, secondsToTicks(getOrDefault(COOLDOWN_SECONDS)));
    }

    public static int getIFrameTicks() {
        return secondsToTicks(getOrDefault(IFRAME_SECONDS));
    }

    public static int getStaminaRegenDelayTicks() {
        return secondsToTicks(getOrDefault(STAMINA_REGEN_DELAY_SECONDS));
    }

    public static int getBaseStaminaRegenTicks() {
        return Math.max(1, secondsToTicks(getOrDefault(STAMINA_REGEN_SECONDS)));
    }

    public static Snapshot toSnapshot() {
        return new Snapshot(
                getOrDefault(DODGE_POWER),
                getOrDefault(ROLL_FORWARD_MULTIPLIER),
                getOrDefault(DODGE_UPWARD_LIFT),
                getOrDefault(COOLDOWN_SECONDS),
                getOrDefault(ALLOW_IN_AIR),
                getOrDefault(AIR_DODGE_MULTIPLIER),
                getOrDefault(AIR_DODGE_FALL_DAMPENING),
                getOrDefault(AIR_DODGE_FALL_DISTANCE_REDUCTION),
                getOrDefault(ALLOW_IN_WATER),
                getOrDefault(WATER_DODGE_MULTIPLIER),
                getOrDefault(SWIM_LEAP_POSE_SECONDS),
                getOrDefault(SWIM_LEAP_GRAVITY_SCALE),
                getOrDefault(BACKSTEP_WHEN_STILL),
                getOrDefault(ALLOW_WHILE_USING_ITEM),
                getOrDefault(STOP_USING_ITEM_ON_DODGE),
                getOrDefault(ALLOW_WHILE_SNEAKING),
                getOrDefault(ALLOW_HYBRID_PREDICTION),
                getOrDefault(MAX_STAMINA_CHARGES),
                getOrDefault(STAMINA_REGEN_SECONDS),
                getOrDefault(STAMINA_REGEN_DELAY_SECONDS),
                getOrDefault(DEPLETED_REGEN_DELAY_SECONDS),
                getOrDefault(RESET_REGEN_ON_DODGE),
                getOrDefault(INFINITE_STAMINA_IN_CREATIVE),
                getOrDefault(ENABLE_HUNGER_PENALTY),
                getOrDefault(WEAK_DODGE_HUNGER_THRESHOLD),
                getOrDefault(WEAK_DODGE_MULTIPLIER),
                getOrDefault(WEAK_DODGE_REGEN_PENALTY),
                getOrDefault(BLOCK_DODGE_HUNGER_THRESHOLD),
                getOrDefault(DODGE_EXHAUSTION),
                getOrDefault(ENABLE_ARMOR_WEIGHT),
                getOrDefault(ARMOR_TOUGHNESS_WEIGHT),
                getOrDefault(ARMOR_POWER_PENALTY_MAX),
                getOrDefault(ARMOR_REGEN_PENALTY_MAX),
                getOrDefault(IFRAME_SECONDS),
                getOrDefault(ENABLE_PERFECT_DODGE),
                getOrDefault(PERFECT_DODGE_STAMINA_REFUND),
                getOrDefault(PERFECT_DODGE_SPEED_SECONDS),
                getOrDefault(PERFECT_DODGE_PARTICLES),
                getOrDefault(PERFECT_DODGE_SOUND)
        );
    }

    public static Snapshot defaultsSnapshot() {
        return new Snapshot(
                DODGE_POWER.getDefault(),
                ROLL_FORWARD_MULTIPLIER.getDefault(),
                DODGE_UPWARD_LIFT.getDefault(),
                COOLDOWN_SECONDS.getDefault(),
                ALLOW_IN_AIR.getDefault(),
                AIR_DODGE_MULTIPLIER.getDefault(),
                AIR_DODGE_FALL_DAMPENING.getDefault(),
                AIR_DODGE_FALL_DISTANCE_REDUCTION.getDefault(),
                ALLOW_IN_WATER.getDefault(),
                WATER_DODGE_MULTIPLIER.getDefault(),
                SWIM_LEAP_POSE_SECONDS.getDefault(),
                SWIM_LEAP_GRAVITY_SCALE.getDefault(),
                BACKSTEP_WHEN_STILL.getDefault(),
                ALLOW_WHILE_USING_ITEM.getDefault(),
                STOP_USING_ITEM_ON_DODGE.getDefault(),
                ALLOW_WHILE_SNEAKING.getDefault(),
                ALLOW_HYBRID_PREDICTION.getDefault(),
                MAX_STAMINA_CHARGES.getDefault(),
                STAMINA_REGEN_SECONDS.getDefault(),
                STAMINA_REGEN_DELAY_SECONDS.getDefault(),
                DEPLETED_REGEN_DELAY_SECONDS.getDefault(),
                RESET_REGEN_ON_DODGE.getDefault(),
                INFINITE_STAMINA_IN_CREATIVE.getDefault(),
                ENABLE_HUNGER_PENALTY.getDefault(),
                WEAK_DODGE_HUNGER_THRESHOLD.getDefault(),
                WEAK_DODGE_MULTIPLIER.getDefault(),
                WEAK_DODGE_REGEN_PENALTY.getDefault(),
                BLOCK_DODGE_HUNGER_THRESHOLD.getDefault(),
                DODGE_EXHAUSTION.getDefault(),
                ENABLE_ARMOR_WEIGHT.getDefault(),
                ARMOR_TOUGHNESS_WEIGHT.getDefault(),
                ARMOR_POWER_PENALTY_MAX.getDefault(),
                ARMOR_REGEN_PENALTY_MAX.getDefault(),
                IFRAME_SECONDS.getDefault(),
                ENABLE_PERFECT_DODGE.getDefault(),
                PERFECT_DODGE_STAMINA_REFUND.getDefault(),
                PERFECT_DODGE_SPEED_SECONDS.getDefault(),
                PERFECT_DODGE_PARTICLES.getDefault(),
                PERFECT_DODGE_SOUND.getDefault()
        );
    }

    public record Snapshot(
            double dodgePower,
            double rollForwardMultiplier,
            double dodgeUpwardLift,
            double cooldownSeconds,
            boolean allowInAir,
            double airDodgeMultiplier,
            double airDodgeFallDampening,
            double airDodgeFallDistanceReduction,
            boolean allowInWater,
            double waterDodgeMultiplier,
            double swimLeapPoseSeconds,
            double swimLeapGravityScale,
            boolean backstepWhenStill,
            boolean allowWhileUsingItem,
            boolean stopUsingItemOnDodge,
            boolean allowWhileSneaking,
            boolean allowHybridPrediction,
            int maxStaminaCharges,
            double staminaRegenSeconds,
            double staminaRegenDelaySeconds,
            double depletedRegenDelaySeconds,
            boolean resetRegenOnDodge,
            boolean infiniteStaminaInCreative,
            boolean enableHungerPenalty,
            int weakDodgeHungerThreshold,
            double weakDodgeMultiplier,
            double weakDodgeRegenPenalty,
            int blockDodgeHungerThreshold,
            double dodgeExhaustion,
            boolean enableArmorWeight,
            double armorToughnessWeight,
            double armorPowerPenaltyMax,
            double armorRegenPenaltyMax,
            double iFrameSeconds,
            boolean enablePerfectDodge,
            int perfectDodgeStaminaRefund,
            double perfectDodgeSpeedSeconds,
            boolean perfectDodgeParticles,
            boolean perfectDodgeSound
    ) {
        public static final StreamCodec<ByteBuf, Snapshot> STREAM_CODEC =
                StreamCodec.of(Snapshot::writeToBuf, Snapshot::readFromBuf);

        public int getBaseCooldownTicks() {
            return Math.max(1, secondsToTicks(cooldownSeconds));
        }

        public int getBaseIFrameTicks() {
            return secondsToTicks(iFrameSeconds);
        }

        public int getStaminaRegenDelayTicks() {
            return secondsToTicks(staminaRegenDelaySeconds);
        }

        public int getDepletedRegenDelayTicks() {
            return secondsToTicks(depletedRegenDelaySeconds);
        }

        public int getSwimLeapPoseTicks() {
            return secondsToTicks(swimLeapPoseSeconds);
        }

        public int getBaseStaminaRegenTicks() {
            return Math.max(1, secondsToTicks(staminaRegenSeconds));
        }

        private static void writeToBuf(ByteBuf buf, Snapshot s) {
            buf.writeDouble(s.dodgePower());
            buf.writeDouble(s.rollForwardMultiplier());
            buf.writeDouble(s.dodgeUpwardLift());
            buf.writeDouble(s.cooldownSeconds());
            buf.writeBoolean(s.allowInAir());
            buf.writeDouble(s.airDodgeMultiplier());
            buf.writeDouble(s.airDodgeFallDampening());
            buf.writeDouble(s.airDodgeFallDistanceReduction());
            buf.writeBoolean(s.allowInWater());
            buf.writeDouble(s.waterDodgeMultiplier());
            buf.writeDouble(s.swimLeapPoseSeconds());
            buf.writeDouble(s.swimLeapGravityScale());
            buf.writeBoolean(s.backstepWhenStill());
            buf.writeBoolean(s.allowWhileUsingItem());
            buf.writeBoolean(s.stopUsingItemOnDodge());
            buf.writeBoolean(s.allowWhileSneaking());
            buf.writeBoolean(s.allowHybridPrediction());
            ByteBufCodecs.VAR_INT.encode(buf, s.maxStaminaCharges());
            buf.writeDouble(s.staminaRegenSeconds());
            buf.writeDouble(s.staminaRegenDelaySeconds());
            buf.writeDouble(s.depletedRegenDelaySeconds());
            buf.writeBoolean(s.resetRegenOnDodge());
            buf.writeBoolean(s.infiniteStaminaInCreative());
            buf.writeBoolean(s.enableHungerPenalty());
            ByteBufCodecs.VAR_INT.encode(buf, s.weakDodgeHungerThreshold());
            buf.writeDouble(s.weakDodgeMultiplier());
            buf.writeDouble(s.weakDodgeRegenPenalty());
            ByteBufCodecs.VAR_INT.encode(buf, s.blockDodgeHungerThreshold());
            buf.writeDouble(s.dodgeExhaustion());
            buf.writeBoolean(s.enableArmorWeight());
            buf.writeDouble(s.armorToughnessWeight());
            buf.writeDouble(s.armorPowerPenaltyMax());
            buf.writeDouble(s.armorRegenPenaltyMax());
            buf.writeDouble(s.iFrameSeconds());
            buf.writeBoolean(s.enablePerfectDodge());
            ByteBufCodecs.VAR_INT.encode(buf, s.perfectDodgeStaminaRefund());
            buf.writeDouble(s.perfectDodgeSpeedSeconds());
            buf.writeBoolean(s.perfectDodgeParticles());
            buf.writeBoolean(s.perfectDodgeSound());
        }

        private static Snapshot readFromBuf(ByteBuf buf) {
            return new Snapshot(
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readBoolean(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readBoolean(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    buf.readDouble(),
                    buf.readDouble(),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    buf.readDouble(),
                    buf.readBoolean(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readBoolean(),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    buf.readDouble(),
                    buf.readBoolean(),
                    buf.readBoolean()
            );
        }
    }
}