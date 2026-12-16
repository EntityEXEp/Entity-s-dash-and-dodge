package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.DodgeAttachments;
import com.entityexep.entitys_dodge.DodgeEvents;
import com.entityexep.entitys_dodge.EntitysDodge;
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
import net.minecraft.sounds.SoundEvents;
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
        int foodLevel = player.getFoodData().getFoodLevel();
        if (!canPlayerDodge(player, onGround, foodLevel)) {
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

        Vec3 direction = resolveWorldDirection(player, fwd, str);
        if (direction == null) {
            return;
        }

        DodgeType dodgeType = DodgeType.fromInput(fwd, str);
        double power = computeDodgePower(player, dodgeType, onGround, foodLevel);

        int charges = getOrInitCharges(player);
        boolean infinite = player.isCreative() && Config.INFINITE_STAMINA_IN_CREATIVE.getAsBoolean();
        int initialCost = infinite ? 0 : 1;

        DodgeEvent.Pre preEvent = new DodgeEvent.Pre(player, dodgeType, power, initialCost, Config.getIFrameTicks());
        NeoForge.EVENT_BUS.post(preEvent);
        if (preEvent.isCanceled() || preEvent.getPower() <= 0.0) {
            return;
        }

        int finalCost = infinite ? 0 : Math.max(0, preEvent.getStaminaCost());
        if (finalCost > charges) {
            return;
        }

        int finalIFrames = Math.max(0, preEvent.getIFrameTicks());
        applyDodgeState(player, dodgeType, finalIFrames, charges, finalCost, onGround);

        double finalPower = preEvent.getPower();
        PacketDistributor.sendToPlayer(player, new DodgeConfirmPayload(
                dodgeType.ordinal(),
                direction.x,
                direction.z,
                finalPower,
                Config.DODGE_UPWARD_LIFT.get(),
                onGround
        ));
        PacketDistributor.sendToPlayersTrackingEntity(player, new DodgeAnimSyncPayload(
                player.getId(),
                dodgeType.ordinal()
        ));

        spawnDodgeFeedback(player, dodgeType, onGround);
        NeoForge.EVENT_BUS.post(new DodgeEvent.Post(player, dodgeType, finalPower, finalCost));
    }

    private static boolean canPlayerDodge(ServerPlayer player, boolean onGround, int foodLevel) {
        if (!player.isAlive()
                || player.isSpectator()
                || player.isPassenger()
                || player.isSleeping()
                || player.getAbilities().flying
                || player.isFallFlying()
                || player.onClimbable()
                || player.isInWater()
                || player.isInLava()) {
            return false;
        }
        if (!onGround && !Config.ALLOW_IN_AIR.getAsBoolean()) {
            return false;
        }
        if (player.getData(DodgeAttachments.COOLDOWN_TICKS) > 0) {
            return false;
        }
        return player.isCreative()
                || !Config.ENABLE_HUNGER_PENALTY.getAsBoolean()
                || foodLevel > Config.BLOCK_DODGE_HUNGER_THRESHOLD.get();
    }

    private static Vec3 resolveWorldDirection(ServerPlayer player, int fwd, int str) {
        float yawRad = player.getYRot() * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yawRad);
        double cos = Mth.cos(yawRad);

        double dirX = str * cos - fwd * sin;
        double dirZ = fwd * cos + str * sin;

        Vec3 horiz = new Vec3(dirX, 0.0, dirZ);
        if (horiz.lengthSqr() < 1.0E-6) {
            return null;
        }
        return horiz.normalize();
    }

    private static double computeDodgePower(ServerPlayer player, DodgeType dodgeType, boolean onGround, int foodLevel) {
        double power = Config.DODGE_POWER.get();
        if (dodgeType.isForwardRoll()) {
            power *= Config.ROLL_FORWARD_MULTIPLIER.get();
        }
        if (!onGround) {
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
            int charges,
            int finalCost,
            boolean onGround
    ) {
        if (onGround) {
            player.resetFallDistance();
        }

        player.setData(DodgeAttachments.COOLDOWN_TICKS, Config.getCooldownTicks());
        player.setData(DodgeAttachments.IFRAME_TICKS, iFrameTicks);
        player.setData(DodgeAttachments.LAST_DODGE_TYPE, dodgeType.name());
        player.setData(DodgeAttachments.PERFECT_DODGE_TRIGGERED, false);

        if (finalCost > 0) {
            int maxCharges = Config.MAX_STAMINA_CHARGES.get();
            int nextCharges = Math.max(0, charges - finalCost);
            player.setData(DodgeAttachments.STAMINA_CHARGES, nextCharges);
            if (Config.RESET_REGEN_ON_DODGE.getAsBoolean() || charges >= maxCharges) {
                player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            }
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, Config.getStaminaRegenDelayTicks());
        }
        DodgeEvents.syncStamina(player);
    }

    private static void spawnDodgeFeedback(ServerPlayer player, DodgeType dodgeType, boolean onGround) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        float pitch = dodgeType.isForwardRoll() ? 1.15F : 1.38F;
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.50F, pitch);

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