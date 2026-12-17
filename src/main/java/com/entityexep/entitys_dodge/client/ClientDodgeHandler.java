package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.DodgeRules;
import com.entityexep.entitys_dodge.api.DodgeEvent;
import com.entityexep.entitys_dodge.api.DodgeType;
import com.entityexep.entitys_dodge.network.DodgeConfirmPayload;
import com.entityexep.entitys_dodge.network.DodgeRequestPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ClientDodgeHandler {
    private static final int REQUEST_TIMEOUT_TICKS = 8;

    private static int clientCooldownTicks = 0;
    private static int pendingRequestTicks = 0;
    private static int nextRequestId = 1;
    private static PredictedDodge activePrediction = null;

    private ClientDodgeHandler() {
    }

    public static boolean tryInitiateDodge(LocalPlayer player, int forwardInput, int strafeInput) {
        if (player == null || isDodgeBlocked()) {
            return false;
        }

        Config.Snapshot settings = ClientStaminaData.getServerConfig();
        int fwd = Integer.compare(forwardInput, 0);
        int str = Integer.compare(strafeInput, 0);
        if (fwd == 0 && str == 0) {
            if (settings.backstepWhenStill()) {
                fwd = -1;
            } else {
                return false;
            }
        }

        boolean infinite = player.isCreative() && settings.infiniteStaminaInCreative();
        if (!infinite && !ClientStaminaData.hasCharge()) {
            return false;
        }
        if (!DodgeRules.canDodgeInState(player, settings)) {
            return false;
        }

        boolean onGround = player.onGround();
        boolean inWater = player.isInWater();
        boolean swimming = player.isSwimming();
        DodgeType dodgeType = DodgeType.fromInput(fwd, str);

        DodgeEvent.CanDodge canEvent = new DodgeEvent.CanDodge(player, dodgeType, onGround, inWater, swimming);
        NeoForge.EVENT_BUS.post(canEvent);
        if (canEvent.isCanceled()) {
            if (canEvent.getDenyMessage() != null) {
                player.displayClientMessage(canEvent.getDenyMessage(), true);
            }
            return false;
        }

        boolean swimDodge = inWater && swimming;
        Vec3 direction = DodgeRules.resolveDodgeDirection(player.getYRot(), player.getXRot(), fwd, str, swimDodge);
        if (direction == null) {
            return false;
        }

        int requestId = allocateRequestId();
        boolean predict = settings.allowHybridPrediction();
        if (predict) {
            double power = DodgeRules.computeDodgePower(player, settings, dodgeType, onGround, inWater);
            int cooldown = DodgeRules.computeCooldownTicks(player, settings);
            DodgeRules.DodgeContext ctx = new DodgeRules.DodgeContext(onGround, inWater, swimming);

            DodgeRules.applyDodgeMotion(player, direction, power, settings.dodgeUpwardLift(), settings, ctx);
            DodgeCameraHandler.startDodge(dodgeType, inWater, swimDodge);
            DodgeAnimationHandler.playDodge(player, dodgeType, swimDodge);

            clientCooldownTicks = cooldown;
            ClientStaminaData.onPredictedDodge(cooldown, infinite);
            activePrediction = new PredictedDodge(requestId, dodgeType, direction, power, settings.dodgeUpwardLift());
        } else {
            pendingRequestTicks = REQUEST_TIMEOUT_TICKS;
            activePrediction = null;
        }

        PacketDistributor.sendToServer(new DodgeRequestPayload(
                requestId,
                fwd,
                str,
                player.getYRot(),
                player.getXRot(),
                predict
        ));
        return true;
    }

    public static void confirmDodge(DodgeConfirmPayload payload) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        pendingRequestTicks = 0;
        clientCooldownTicks = Math.max(1, payload.cooldownTicks());

        DodgeType dodgeType = payload.dodgeType();
        DodgeConfirmPayload.MotionData motion = payload.motion();
        Vec3 direction = new Vec3(motion.dirX(), motion.dirY(), motion.dirZ());
        DodgeRules.DodgeContext ctx = payload.context();
        Config.Snapshot settings = ClientStaminaData.getServerConfig();

        PredictedDodge prediction = activePrediction;
        activePrediction = null;

        if (payload.predicted() && prediction != null && prediction.requestId() == payload.requestId()) {
            boolean modifiedByServer = Math.abs(motion.power() - prediction.power()) > 0.05
                    || Math.abs(motion.upwardLift() - prediction.upwardLift()) > 0.05
                    || direction.distanceToSqr(prediction.direction()) > 0.02;
            if (modifiedByServer) {
                DodgeRules.applyDodgeMotion(player, direction, motion.power(), motion.upwardLift(), settings, ctx);
            }
            if (dodgeType != prediction.dodgeType()) {
                boolean swimDodge = ctx.inWater() && ctx.swimming();
                DodgeCameraHandler.startDodge(dodgeType, ctx.inWater(), swimDodge);
                DodgeAnimationHandler.playDodge(player, dodgeType, swimDodge);
            }
            return;
        }

        boolean swimDodge = ctx.inWater() && ctx.swimming();
        DodgeRules.applyDodgeMotion(player, direction, motion.power(), motion.upwardLift(), settings, ctx);
        DodgeCameraHandler.startDodge(dodgeType, ctx.inWater(), swimDodge);
        DodgeAnimationHandler.playDodge(player, dodgeType, swimDodge);
    }

    public static void rejectDodge(int requestId, Component denyMessage) {
        LocalPlayer player = Minecraft.getInstance().player;
        pendingRequestTicks = 0;

        if (activePrediction != null && activePrediction.requestId() == requestId) {
            activePrediction = null;
            clientCooldownTicks = 0;
            DodgeCameraHandler.clear();
            if (player != null) {
                DodgeAnimationHandler.stopDodge(player);
                player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
            }
        }

        if (player != null && denyMessage != null) {
            player.displayClientMessage(denyMessage, true);
        }
    }

    public static void onClientTickPost() {
        if (clientCooldownTicks > 0) {
            clientCooldownTicks--;
        }
        if (pendingRequestTicks > 0) {
            pendingRequestTicks--;
        }
        DodgeCameraHandler.tick();
    }

    public static boolean isDodgeBlocked() {
        return clientCooldownTicks > 0 || pendingRequestTicks > 0;
    }

    public static void clear() {
        clientCooldownTicks = 0;
        pendingRequestTicks = 0;
        activePrediction = null;
        DodgeCameraHandler.clear();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            DodgeAnimationHandler.stopDodge(player);
        }
    }

    private static int allocateRequestId() {
        int id = nextRequestId++;
        if (nextRequestId <= 0) {
            nextRequestId = 1;
        }
        return id;
    }

    private record PredictedDodge(
            int requestId,
            DodgeType dodgeType,
            Vec3 direction,
            double power,
            double upwardLift
    ) {
    }
}