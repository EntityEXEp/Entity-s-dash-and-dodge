package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.DodgeAttachments;
import com.entityexep.entitys_dodge.EntitysDodge;
import io.netty.buffer.ByteBuf;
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
import net.minecraft.world.phys.Vec3;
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

        // Validate player state server-side before applying dodge impulse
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

        // Clamp input axes to -1, 0, or 1 to prevent invalid packet values
        int fwd = Integer.compare(payload.forward(), 0);
        int str = Integer.compare(payload.strafe(), 0);

        if (fwd == 0 && str == 0) {
            if (Config.BACKSTEP_WHEN_STILL.get()) {
                fwd = -1; // Backstep when no directional key is held
            } else {
                return;
            }
        }

        float yawRad = player.getYRot() * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yawRad);
        double cos = Mth.cos(yawRad);

        // Convert local movement input to world-space horizontal vector
        double dirX = str * cos - fwd * sin;
        double dirZ = fwd * cos + str * sin;

        Vec3 horiz = new Vec3(dirX, 0.0, dirZ);
        if (horiz.lengthSqr() < 1.0E-6) {
            return;
        }
        horiz = horiz.normalize();

        double power = Config.DODGE_POWER.get();
        if (!onGround) {
            power *= Config.AIR_DODGE_MULTIPLIER.get();
        }

        double vy = onGround
                ? Math.max(player.getDeltaMovement().y, Config.DODGE_UPWARD_LIFT.get())
                : Math.max(player.getDeltaMovement().y, 0.08);

        player.setDeltaMovement(horiz.x * power, vy, horiz.z * power);
        player.hurtMarked = true;
        if (onGround) {
            player.fallDistance = 0.0F;
        }

        player.setData(DodgeAttachments.COOLDOWN_TICKS, Config.COOLDOWN_TICKS.get());
        player.setData(DodgeAttachments.IFRAME_TICKS, Config.IFRAME_TICKS.get());

        if (player.level() instanceof ServerLevel level) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.55F, 1.35F);
            level.sendParticles(ParticleTypes.CLOUD,
                    player.getX(), player.getY() + 0.15, player.getZ(),
                    8, 0.25, 0.1, 0.25, 0.03);
        }
    }
}