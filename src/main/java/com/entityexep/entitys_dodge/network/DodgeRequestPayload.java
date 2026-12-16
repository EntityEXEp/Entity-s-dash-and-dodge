package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.DodgeAttachments;
import com.entityexep.entitys_dodge.DodgeEvents;
import com.entityexep.entitys_dodge.EntitysDodge;
import com.entityexep.entitys_dodge.ModSounds;
import com.entityexep.entitys_dodge.ModStats;
import com.entityexep.entitys_dodge.api.DodgeEvent;
import com.entityexep.entitys_dodge.api.DodgeType;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DodgeRequestPayload(int forward, int strafe) implements CustomPacketPayload {

    public static final Type<DodgeRequestPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "dodge_request"));

    public static final StreamCodec<ByteBuf, DodgeRequestPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DodgeRequestPayload::forward,
            ByteBufCodecs.VAR_INT, DodgeRequestPayload::strafe,
            DodgeRequestPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnServer(DodgeRequestPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }

        boolean onGround = player.onGround();
        boolean inWater = player.isInWater();
        boolean swimming = player.isSwimming();
        int foodLevel = player.getFoodData().getFoodLevel();
        if (!canPlayerDodge(player, onGround, inWater, foodLevel)) {
            return;
        }

        int fwd = Integer.compare(payload.forward(), 0);
        int str = Integer.compare(payload.strafe(), 0);
        if (fwd == 0 && str == 0) {
            if (Config.BACKSTEP_WHEN_STILL.getAsBoolean()) {
                fwd = -1;
            } else {
                return;
            }
        }

        boolean swimDodge = inWater && swimming;
        Vec3 direction = resolveDodgeDirection(player, fwd, str, swimDodge);
        if (direction == null) {
            return;
        }

        DodgeType dodgeType = DodgeType.fromInput(fwd, str);
        double power = computeDodgePower(player, dodgeType, onGround, inWater, foodLevel);

        int charges = getOrInitCharges(player);
        boolean infinite = player.isCreative() && Config.INFINITE_STAMINA_IN_CREATIVE.getAsBoolean();
        int initialCost = infinite ? 0 : 1;

        DodgeEvent.Pre preEvent = new DodgeEvent.Pre(
                player,
                dodgeType,
                direction,
                onGround,
                inWater,
                swimDodge,
                power,
                Config.DODGE_UPWARD_LIFT.get(),
                initialCost,
                Config.getIFrameTicks(),
                Config.getCooldownTicks()
        );
        NeoForge.EVENT_BUS.post(preEvent);
        if (preEvent.isCanceled() || preEvent.getPower() <= 0.0) {
            return;
        }

        int finalCost = infinite ? 0 : Math.max(0, preEvent.getStaminaCost());
        if (finalCost > charges) {
            return;
        }

        double finalPower = preEvent.getPower();
        double finalUpwardLift = Math.max(0.0, preEvent.getUpwardLift());
        int finalIFrames = Math.max(0, preEvent.getIFrameTicks());
        int finalCooldownTicks = Math.max(1, preEvent.getCooldownTicks());

        applyDodgeState(player, dodgeType, finalIFrames, finalCooldownTicks, charges, finalCost, onGround);

        PacketDistributor.sendToPlayer(player, new DodgeConfirmPayload(
                dodgeType.ordinal(),
                direction.x,
                direction.y,
                direction.z,
                finalPower,
                finalUpwardLift,
                finalCooldownTicks,
                onGround,
                inWater,
                swimming
        ));
        PacketDistributor.sendToPlayersTrackingEntity(player, new DodgeAnimSyncPayload(
                player.getId(),
                dodgeType.ordinal(),
                swimDodge
        ));

        spawnDodgeFeedback(player, dodgeType, onGround, inWater);
        NeoForge.EVENT_BUS.post(new DodgeEvent.Post(
                player,
                dodgeType,
                direction,
                onGround,
                inWater,
                swimDodge,
                finalPower,
                finalCost,
                finalIFrames,
                finalCooldownTicks
        ));
    }

    private static boolean canPlayerDodge(ServerPlayer player, boolean onGround, boolean inWater, int foodLevel) {
        if (!player.isAlive()
                || player.isSpectator()
                || player.isPassenger()
                || player.isSleeping()
                || player.getAbilities().flying
                || player.isFallFlying()
                || player.onClimbable()
                || player.isInLava()
                || player.isAutoSpinAttack()
                || player.isInPowderSnow) {
            return false;
        }
        if (!Config.ALLOW_WHILE_USING_ITEM.getAsBoolean() && player.isUsingItem()) {
            return false;
        }
        if (inWater) {
            if (!Config.ALLOW_IN_WATER.getAsBoolean()) {
                return false;
            }
        } else if (!onGround && !Config.ALLOW_IN_AIR.getAsBoolean()) {
            return false;
        }
        if (player.getData(DodgeAttachments.COOLDOWN_TICKS) > 0) {
            return false;
        }
        return player.isCreative()
                || !Config.ENABLE_HUNGER_PENALTY.getAsBoolean()
                || foodLevel > Config.BLOCK_DODGE_HUNGER_THRESHOLD.get();
    }

    private static Vec3 resolveDodgeDirection(ServerPlayer player, int fwd, int str, boolean use3DSwim) {
        float yawRad = player.getYRot() * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yawRad);
        double cos = Mth.cos(yawRad);

        if (use3DSwim) {
            Vec3 look = player.getLookAngle();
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

    private static double computeDodgePower(
            ServerPlayer player,
            DodgeType dodgeType,
            boolean onGround,
            boolean inWater,
            int foodLevel
    ) {
        double power = Config.DODGE_POWER.get();
        if (dodgeType.isForwardRoll()) {
            power *= Config.ROLL_FORWARD_MULTIPLIER.get();
        }
        if (inWater) {
            power *= Config.WATER_DODGE_MULTIPLIER.get();
        } else if (!onGround) {
            power *= Config.AIR_DODGE_MULTIPLIER.get();
        }
        if (!player.isCreative()
                && Config.ENABLE_HUNGER_PENALTY.getAsBoolean()
                && foodLevel <= Config.WEAK_DODGE_HUNGER_THRESHOLD.get()) {
            power *= Config.WEAK_DODGE_MULTIPLIER.get();
        }
        if (Config.ENABLE_ARMOR_WEIGHT.getAsBoolean()) {
            power *= 1.0 - DodgeEvents.getArmorFactor(player) * Config.ARMOR_POWER_PENALTY_MAX.get();
        }
        return power;
    }

    private static int getOrInitCharges(ServerPlayer player) {
        int charges = player.getData(DodgeAttachments.STAMINA_CHARGES);
        if (charges < 0) {
            charges = Config.MAX_STAMINA_CHARGES.get();
            player.setData(DodgeAttachments.STAMINA_CHARGES, charges);
        }
        return charges;
    }

    private static void applyDodgeState(
            ServerPlayer player,
            DodgeType dodgeType,
            int iFrameTicks,
            int cooldownTicks,
            int charges,
            int finalCost,
            boolean onGround
    ) {
        if (onGround) {
            player.resetFallDistance();
        }

        player.setData(DodgeAttachments.COOLDOWN_TICKS, cooldownTicks);
        player.setData(DodgeAttachments.IFRAME_TICKS, iFrameTicks);
        player.setData(DodgeAttachments.LAST_DODGE_TYPE, dodgeType.name());
        player.setData(DodgeAttachments.PERFECT_DODGE_TRIGGERED, false);
        player.awardStat(ModStats.DASHES_PERFORMED.get());

        if (finalCost > 0) {
            int maxCharges = Config.MAX_STAMINA_CHARGES.get();
            int nextCharges = Math.max(0, charges - finalCost);
            player.setData(DodgeAttachments.STAMINA_CHARGES, nextCharges);

            int normalDelay = Config.getStaminaRegenDelayTicks();
            int exhaustedDelay = Config.getExhaustedRegenDelayTicks();
            boolean exhausted = nextCharges == 0 && exhaustedDelay > 0;

            if (exhausted || Config.RESET_REGEN_ON_DODGE.getAsBoolean() || charges >= maxCharges) {
                player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            }
            player.setData(
                    DodgeAttachments.STAMINA_DELAY_TICKS,
                    exhausted ? Math.max(normalDelay, exhaustedDelay) : normalDelay
            );
        }
        DodgeEvents.syncStamina(player);
    }

    private static void spawnDodgeFeedback(
            ServerPlayer player,
            DodgeType dodgeType,
            boolean onGround,
            boolean inWater
    ) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        if (inWater) {
            float pitch = dodgeType.isForwardRoll() ? 1.05F : 1.25F;
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.DODGE_SWIM.get(), SoundSource.PLAYERS, 0.65F, pitch);
            level.sendParticles(ParticleTypes.BUBBLE,
                    player.getX(), player.getY() + 0.5, player.getZ(),
                    12, 0.30, 0.25, 0.30, 0.06);
            level.sendParticles(ParticleTypes.SPLASH,
                    player.getX(), player.getY() + 0.6, player.getZ(),
                    6, 0.25, 0.15, 0.25, 0.05);
            return;
        }

        float pitch = dodgeType.isForwardRoll() ? 1.15F : 1.38F;
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.DODGE_DASH.get(), SoundSource.PLAYERS, 0.50F, pitch);

        if (onGround) {
            BlockState groundState = level.getBlockState(player.getOnPos());
            if (!groundState.isAir() && groundState.getRenderShape() != RenderShape.INVISIBLE) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundState),
                        player.getX(), player.getY() + 0.05, player.getZ(),
                        10, 0.22, 0.05, 0.22, 0.12);
            }
            level.sendParticles(ParticleTypes.POOF,
                    player.getX(), player.getY() + 0.1, player.getZ(),
                    3, 0.18, 0.05, 0.18, 0.02);
        } else {
            level.sendParticles(ParticleTypes.POOF,
                    player.getX(), player.getY() + 0.1, player.getZ(),
                    4, 0.20, 0.08, 0.20, 0.02);
        }
    }
}