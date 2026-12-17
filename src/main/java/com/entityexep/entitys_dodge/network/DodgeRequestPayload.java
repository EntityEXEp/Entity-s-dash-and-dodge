package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.DodgeAttachments;
import com.entityexep.entitys_dodge.DodgeAttributes;
import com.entityexep.entitys_dodge.DodgeEvents;
import com.entityexep.entitys_dodge.DodgeRules;
import com.entityexep.entitys_dodge.EntitysDodge;
import com.entityexep.entitys_dodge.ServerWorldConfig;
import com.entityexep.entitys_dodge.api.DodgeEvent;
import com.entityexep.entitys_dodge.api.DodgeType;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DodgeRequestPayload(
        int requestId,
        int forward,
        int strafe,
        float yaw,
        float pitch,
        boolean predicted
) implements CustomPacketPayload {

    public static final Type<DodgeRequestPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "dodge_request"));

    public static final StreamCodec<ByteBuf, DodgeRequestPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DodgeRequestPayload::requestId,
            ByteBufCodecs.VAR_INT, DodgeRequestPayload::forward,
            ByteBufCodecs.VAR_INT, DodgeRequestPayload::strafe,
            ByteBufCodecs.FLOAT, DodgeRequestPayload::yaw,
            ByteBufCodecs.FLOAT, DodgeRequestPayload::pitch,
            ByteBufCodecs.BOOL, DodgeRequestPayload::predicted,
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

        Config.Snapshot settings = ServerWorldConfig.getEffectiveSnapshot();
        DodgeAttributes.applyConfigBaseValues(player, settings);

        if (!Float.isFinite(payload.yaw()) || !Float.isFinite(payload.pitch())) {
            reject(player, payload.requestId(), null, false);
            return;
        }

        boolean onGround = player.onGround();
        boolean inWater = player.isInWater();
        boolean swimming = player.isSwimming();

        if (!DodgeRules.canDodgeInState(player, settings)
                || player.getData(DodgeAttachments.COOLDOWN_TICKS) > 0) {
            reject(player, payload.requestId(), null, true);
            return;
        }

        int fwd = Integer.compare(payload.forward(), 0);
        int str = Integer.compare(payload.strafe(), 0);
        if (fwd == 0 && str == 0) {
            if (settings.backstepWhenStill()) {
                fwd = -1;
            } else {
                reject(player, payload.requestId(), null, false);
                return;
            }
        }

        DodgeType dodgeType = DodgeType.fromInput(fwd, str);
        DodgeEvent.CanDodge canEvent = new DodgeEvent.CanDodge(player, dodgeType, onGround, inWater, swimming);
        NeoForge.EVENT_BUS.post(canEvent);
        if (canEvent.isCanceled()) {
            reject(player, payload.requestId(), canEvent.getDenyMessage(), true);
            return;
        }

        boolean swimDodge = inWater && swimming;
        float safeYaw = Mth.wrapDegrees(payload.yaw());
        float safePitch = Mth.clamp(payload.pitch(), -90.0F, 90.0F);
        Vec3 direction = DodgeRules.resolveDodgeDirection(safeYaw, safePitch, fwd, str, swimDodge);
        if (direction == null) {
            reject(player, payload.requestId(), null, false);
            return;
        }

        double power = DodgeRules.computeDodgePower(player, settings, dodgeType, onGround, inWater);
        int maxCharges = DodgeRules.computeMaxStaminaCharges(player, settings);
        int charges = DodgeAttachments.getOrInitStaminaCharges(player, maxCharges);
        boolean infinite = player.isCreative() && settings.infiniteStaminaInCreative();
        int initialCost = infinite ? 0 : 1;
        int initialIFrames = DodgeRules.computeIFrameTicks(player, settings);
        int initialCooldown = DodgeRules.computeCooldownTicks(player, settings);

        DodgeEvent.Context preCtx = new DodgeEvent.Context(
                direction,
                settings.dodgeUpwardLift(),
                initialCooldown,
                onGround,
                inWater,
                swimming
        );
        DodgeEvent.Pre preEvent = new DodgeEvent.Pre(player, dodgeType, preCtx, power, initialCost, initialIFrames);
        NeoForge.EVENT_BUS.post(preEvent);
        if (preEvent.isCanceled() || preEvent.getPower() <= 0.0) {
            reject(player, payload.requestId(), null, true);
            return;
        }

        int finalCost = infinite ? 0 : Math.max(0, preEvent.getStaminaCost());
        if (finalCost > charges) {
            reject(player, payload.requestId(), null, true);
            return;
        }

        Vec3 finalDir = preEvent.getDirection();
        double finalPower = preEvent.getPower();
        double finalLift = preEvent.getUpwardLift();
        int finalIFrames = Math.max(0, preEvent.getIFrameTicks());
        int finalCooldown = Math.max(1, preEvent.getCooldownTicks());
        DodgeRules.DodgeContext motionCtx = new DodgeRules.DodgeContext(onGround, inWater, swimming);

        applyDodgeState(player, settings, dodgeType, finalIFrames, finalCooldown, charges, finalCost);
        DodgeRules.applyDodgeMotion(player, finalDir, finalPower, finalLift, settings, motionCtx);

        if (!player.isCreative() && settings.dodgeExhaustion() > 0.0) {
            player.causeFoodExhaustion((float) settings.dodgeExhaustion());
        }

        DodgeEvents.syncStamina(player, false);
        PacketDistributor.sendToPlayer(player, new DodgeConfirmPayload(
                payload.requestId(),
                payload.predicted(),
                dodgeType.ordinal(),
                new DodgeConfirmPayload.MotionData(finalDir.x, finalDir.y, finalDir.z, finalPower, finalLift),
                finalCooldown,
                motionCtx
        ));
        PacketDistributor.sendToPlayersTrackingEntity(player, new DodgeAnimSyncPayload(
                player.getId(),
                dodgeType.ordinal(),
                swimDodge
        ));

        DodgeEvents.spawnDodgeFeedback(player, dodgeType, onGround, inWater);

        DodgeEvent.Context postCtx = new DodgeEvent.Context(
                finalDir,
                finalLift,
                finalCooldown,
                onGround,
                inWater,
                swimming
        );
        NeoForge.EVENT_BUS.post(new DodgeEvent.Post(player, dodgeType, postCtx, finalPower, finalCost, finalIFrames));
    }

    private static void reject(ServerPlayer player, int requestId, Component denyMessage, boolean resyncStamina) {
        if (resyncStamina) {
            DodgeEvents.syncStamina(player, false);
        }
        PacketDistributor.sendToPlayer(player, new DodgeRejectPayload(requestId, Optional.ofNullable(denyMessage)));
    }

    private static void applyDodgeState(
            ServerPlayer player,
            Config.Snapshot settings,
            DodgeType dodgeType,
            int iFrameTicks,
            int cooldownTicks,
            int charges,
            int finalCost
    ) {
        int activeTicks = dodgeType.isForwardRoll() ? 14 : 10;
        player.setData(DodgeAttachments.COOLDOWN_TICKS, cooldownTicks);
        player.setData(DodgeAttachments.IFRAME_TICKS, iFrameTicks);
        player.setData(DodgeAttachments.ACTIVE_DODGE_TICKS, activeTicks);
        player.setData(DodgeAttachments.LAST_DODGE_TYPE, dodgeType.name());
        player.setData(DodgeAttachments.PERFECT_DODGE_TRIGGERED, false);
        DodgeEvents.recordCooldownMax(player, cooldownTicks);

        if (finalCost > 0) {
            int maxCharges = DodgeRules.computeMaxStaminaCharges(player, settings);
            int nextCharges = Math.max(0, charges - finalCost);
            player.setData(DodgeAttachments.STAMINA_CHARGES, nextCharges);
            if (settings.resetRegenOnDodge() || charges >= maxCharges) {
                player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            }
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, settings.getStaminaRegenDelayTicks());
        }
    }
}