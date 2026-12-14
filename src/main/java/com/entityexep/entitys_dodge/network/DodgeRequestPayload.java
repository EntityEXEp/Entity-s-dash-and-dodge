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

        if (!player.isAlive()
                || player.isSpectator()
                || player.isPassenger()
                || player.isSleeping()
                || player.getAbilities().flying
                || player.isFallFlying()
                || player.onClimbable()
                || player.isInWater()
                || player.isInLava()) {
            return;
        }

        boolean onGround = player.onGround();
        if (!onGround && !Config.ALLOW_IN_AIR.get()) {
            return;
        }

        if (player.getData(DodgeAttachments.COOLDOWN_TICKS) > 0) {
            return;
        }

        int foodLevel = player.getFoodData().getFoodLevel();
        if (!player.isCreative()
                && Config.ENABLE_HUNGER_PENALTY.get()
                && foodLevel <= Config.BLOCK_DODGE_HUNGER_THRESHOLD.get()) {
            return;
        }

        int fwd = Integer.compare(payload.forward(), 0);
        int str = Integer.compare(payload.strafe(), 0);

        if (fwd == 0 && str == 0) {
            if (Config.BACKSTEP_WHEN_STILL.get()) {
                fwd = -1;
            } else {
                return;
            }
        }

        DodgeType dodgeType = DodgeType.fromInput(fwd, str);

        double power = Config.DODGE_POWER.get();
        if (dodgeType.isForwardRoll()) {
            power *= Config.ROLL_FORWARD_MULTIPLIER.get();
        }
        if (!onGround) {
            power *= Config.AIR_DODGE_MULTIPLIER.get();
        }
        if (!player.isCreative()
                && Config.ENABLE_HUNGER_PENALTY.get()
                && foodLevel <= Config.WEAK_DODGE_HUNGER_THRESHOLD.get()) {
            power *= Config.WEAK_DODGE_MULTIPLIER.get();
        }
        if (Config.ENABLE_ARMOR_WEIGHT.get()) {
            power *= 1.0 - DodgeEvents.getArmorFactor(player) * Config.ARMOR_POWER_PENALTY_MAX.get();
        }

        int charges = player.getData(DodgeAttachments.STAMINA_CHARGES);
        if (charges < 0) {
            charges = Config.MAX_STAMINA_CHARGES.get();
            player.setData(DodgeAttachments.STAMINA_CHARGES, charges);
        }

        boolean infinite = player.isCreative() && Config.INFINITE_STAMINA_IN_CREATIVE.get();
        int initialCost = infinite ? 0 : 1;
        int initialIFrames = Config.getIFrameTicks();

        DodgeEvent.Pre preEvent = new DodgeEvent.Pre(player, dodgeType, power, initialCost, initialIFrames);
        NeoForge.EVENT_BUS.post(preEvent);
        if (preEvent.isCanceled() || preEvent.getPower() <= 0.0) {
            return;
        }

        int finalCost = infinite ? 0 : preEvent.getStaminaCost();
        if (finalCost > charges) {
            return;
        }

        float yawRad = player.getYRot() * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yawRad);
        double cos = Mth.cos(yawRad);

        double dirX = str * cos - fwd * sin;
        double dirZ = fwd * cos + str * sin;

        Vec3 horiz = new Vec3(dirX, 0.0, dirZ);
        if (horiz.lengthSqr() < 1.0E-6) {
            return;
        }
        horiz = horiz.normalize();

        double finalPower = preEvent.getPower();
        double vy = onGround
                ? Math.max(player.getDeltaMovement().y, Config.DODGE_UPWARD_LIFT.get())
                : Math.max(player.getDeltaMovement().y, 0.08);

        player.setDeltaMovement(horiz.x * finalPower, vy, horiz.z * finalPower);
        player.hurtMarked = true;
        if (onGround) {
            player.fallDistance = 0.0F;
        }

        player.setData(DodgeAttachments.COOLDOWN_TICKS, Config.getCooldownTicks());
        player.setData(DodgeAttachments.IFRAME_TICKS, preEvent.getIFrameTicks());
        player.setData(DodgeAttachments.LAST_DODGE_TYPE, dodgeType.name());
        player.setData(DodgeAttachments.PERFECT_DODGE_TRIGGERED, false);

        if (finalCost > 0) {
            player.setData(DodgeAttachments.STAMINA_CHARGES, charges - finalCost);
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, Config.getStaminaRegenDelayTicks());
        }
        DodgeEvents.syncStamina(player);

        if (player.level() instanceof ServerLevel level) {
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

        NeoForge.EVENT_BUS.post(new DodgeEvent.Post(player, dodgeType, finalPower, finalCost));
    }
}