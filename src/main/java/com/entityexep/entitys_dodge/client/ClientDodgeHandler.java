package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.DodgeRules;
import com.entityexep.entitys_dodge.api.DodgeEvent;
import com.entityexep.entitys_dodge.api.DodgeType;
import com.entityexep.entitys_dodge.network.DodgeConfirmPayload;
import com.entityexep.entitys_dodge.network.DodgeRequestPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ClientDodgeHandler {
    private static final int REQUEST_TIMEOUT_TICKS = 8;
    private static final int PREDICTION_TIMEOUT_TICKS = 20;
    private static final int STALE_SYNC_GUARD_MAX_TICKS = PREDICTION_TIMEOUT_TICKS;
    private static final int MAX_TIMED_OUT_REQUEST_IDS = 8;
    private static final int REJECT_RESTORE_VEL_MAX_TICKS = 3;
    private static final int SWIM_LAUNCH_WINDOW_TICKS = 10;
    private static final int SPLASH_BLEND_DURATION_TICKS = 8;
    private static final float SPLASH_BLEND_DURATION_F = 8.0F;

    private static final Map<Integer, RemoteLeapState> REMOTE_LEAPS = new ConcurrentHashMap<>();
    private static final Deque<TiltFrame> DOLPHIN_TILT_STACK = new ArrayDeque<>();
    private static final Deque<Integer> TIMED_OUT_REQUEST_IDS = new ArrayDeque<>();

    private static int clientCooldownTicks = 0;
    private static int clientCoyoteTicks = 0;
    private static int pendingRequestTicks = 0;
    private static int clientSwimPoseTicks = 0;
    private static boolean clientSwimAirborne = false;
    private static float arcPitch = 0.0F;
    private static float prevArcPitch = 0.0F;
    private static int splashBlendTicks = 0;
    private static float splashStartOffset = 0.0F;
    private static float splashBlendOffset = 0.0F;
    private static float prevSplashBlendOffset = 0.0F;
    private static int inputBufferTicks = 0;
    private static int bufferedForward = 0;
    private static int bufferedStrafe = 0;
    private static int nextRequestId = 1;
    private static PredictedDodge activePrediction = null;
    private static int activePredictionAgeTicks = 0;

    private ClientDodgeHandler() {
    }

    public static boolean isSwimLeaping() {
        return clientSwimPoseTicks > 0;
    }

    public static boolean shouldIgnoreStaminaSync(int lastProcessedRequestId) {
        if (activePrediction == null) {
            return false;
        }
        if (lastProcessedRequestId == activePrediction.requestId()) {
            return false;
        }
        return activePredictionAgeTicks <= STALE_SYNC_GUARD_MAX_TICKS;
    }

    public static void onServerCooldownSynced(int cooldownTicks, int lastProcessedRequestId) {
        if (activePrediction != null
                && lastProcessedRequestId != activePrediction.requestId()
                && activePredictionAgeTicks <= STALE_SYNC_GUARD_MAX_TICKS) {
            return;
        }
        clientCooldownTicks = Math.max(0, cooldownTicks);
    }

    public static boolean requestOrBufferDodge(LocalPlayer player, int forwardInput, int strafeInput) {
        if (player == null) {
            return false;
        }
        if (tryInitiateDodge(player, forwardInput, strafeInput, true)) {
            clearInputBuffer();
            return true;
        }

        Config.Snapshot settings = ClientStaminaData.getServerConfig();
        int fwd = Integer.compare(forwardInput, 0);
        int str = Integer.compare(strafeInput, 0);
        if (fwd == 0 && str == 0 && !settings.backstepWhenStill()) {
            return false;
        }

        boolean infinite = player.isCreative() && settings.infiniteStaminaInCreative();
        boolean hasStamina = infinite || ClientStaminaData.hasCharge();
        int effectiveCoyote = getEffectiveCoyoteTicks(player);
        if (isDodgeBlocked()
                && hasStamina
                && DodgeRules.canDodgeInState(player, settings, isSwimLeaping(), effectiveCoyote)) {
            int bufferMax = ClientConfig.INPUT_BUFFER_TICKS.get();
            if (bufferMax > 0) {
                inputBufferTicks = bufferMax;
                bufferedForward = fwd;
                bufferedStrafe = str;
            }
        }
        return false;
    }

    private static boolean tryInitiateDodge(
            LocalPlayer player,
            int forwardInput,
            int strafeInput,
            boolean flashIfUnavailable
    ) {
        Config.Snapshot settings = ClientStaminaData.getServerConfig();
        boolean infinite = player.isCreative() && settings.infiniteStaminaInCreative();
        if (!infinite && !ClientStaminaData.hasCharge()) {
            if (flashIfUnavailable) {
                ClientStaminaData.triggerEmptyFlash();
            }
            return false;
        }
        if (isDodgeBlocked()) {
            return false;
        }

        int fwd = Integer.compare(forwardInput, 0);
        int str = Integer.compare(strafeInput, 0);
        if (fwd == 0 && str == 0) {
            if (!settings.backstepWhenStill()) {
                return false;
            }
            fwd = -1;
        }

        int effectiveCoyote = getEffectiveCoyoteTicks(player);
        if (!DodgeRules.canDodgeInState(player, settings, isSwimLeaping(), effectiveCoyote)) {
            if (flashIfUnavailable && DodgeRules.isBlockedByHunger(player, settings)) {
                ClientStaminaData.triggerEmptyFlash();
            }
            return false;
        }

        return dispatchValidatedDodge(player, settings, fwd, str, infinite, effectiveCoyote);
    }

    private static boolean dispatchValidatedDodge(
            LocalPlayer player,
            Config.Snapshot settings,
            int fwd,
            int str,
            boolean infinite,
            int effectiveCoyote
    ) {
        DodgeType dodgeType = DodgeType.fromInput(fwd, str);
        boolean effectiveOnGround = DodgeRules.isEffectivelyOnGround(player, effectiveCoyote);
        DodgeRules.DodgeContext ctx = new DodgeRules.DodgeContext(
                effectiveOnGround,
                player.isInWater(),
                player.isSwimming()
        );
        if (isCanceledByEvent(player, dodgeType, ctx)) {
            return false;
        }

        boolean swimDodge = ctx.inWater() && ctx.swimming();
        Vec3 direction = DodgeRules.resolveDodgeDirection(player.getYRot(), player.getXRot(), fwd, str, swimDodge);
        if (direction == null) {
            return false;
        }

        int requestId = allocateRequestId();
        boolean predict = settings.allowHybridPrediction();
        if (predict) {
            executePredictedDodge(player, settings, requestId, dodgeType, direction, ctx, infinite);
        } else {
            pendingRequestTicks = REQUEST_TIMEOUT_TICKS;
            activePrediction = null;
            activePredictionAgeTicks = 0;
            ClientStaminaData.clearPredictionSnapshot();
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

    private static boolean isCanceledByEvent(
            LocalPlayer player,
            DodgeType dodgeType,
            DodgeRules.DodgeContext ctx
    ) {
        DodgeEvent.CanDodge canEvent = new DodgeEvent.CanDodge(
                player,
                dodgeType,
                ctx.onGround(),
                ctx.inWater(),
                ctx.swimming()
        );
        NeoForge.EVENT_BUS.post(canEvent);
        if (!canEvent.isCanceled()) {
            return false;
        }
        if (canEvent.getDenyMessage() != null) {
            player.displayClientMessage(canEvent.getDenyMessage(), true);
        }
        return true;
    }

    private static void executePredictedDodge(
            LocalPlayer player,
            Config.Snapshot settings,
            int requestId,
            DodgeType dodgeType,
            Vec3 direction,
            DodgeRules.DodgeContext ctx,
            boolean infinite
    ) {
        boolean swimDodge = ctx.inWater() && ctx.swimming();
        double power = DodgeRules.computeDodgePower(player, settings, dodgeType, ctx.onGround(), ctx.inWater());
        int cooldown = DodgeRules.computeCooldownTicks(player, settings);
        Vec3 preDodgeVelocity = player.getDeltaMovement();
        boolean airDampened = !ctx.onGround()
                && !swimDodge
                && preDodgeVelocity.y < 0.0
                && settings.airDodgeFallDampening() > 0.0;

        DodgeRules.applyDodgeMotion(player, direction, power, settings.dodgeUpwardLift(), settings, ctx);
        DodgeCameraHandler.startDodge(dodgeType, ctx.inWater(), swimDodge);
        DodgeAnimationHandler.playDodge(player, dodgeType, swimDodge);
        if (swimDodge) {
            startClientSwimPose(player, settings);
        }

        clientCoyoteTicks = 0;
        clientCooldownTicks = cooldown;
        ClientStaminaData.onPredictedDodge(cooldown, infinite);
        activePrediction = new PredictedDodge(
                requestId,
                dodgeType,
                direction,
                power,
                settings.dodgeUpwardLift(),
                preDodgeVelocity,
                swimDodge,
                airDampened
        );
        activePredictionAgeTicks = 0;
    }

    public static void confirmDodge(DodgeConfirmPayload payload) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        if (handleTimedOutConfirm(payload.requestId())) {
            return;
        }

        pendingRequestTicks = 0;
        clientCooldownTicks = Math.max(1, payload.cooldownTicks());
        clientCoyoteTicks = 0;

        DodgeType dodgeType = payload.dodgeType();
        DodgeConfirmPayload.MotionData motion = payload.motion();
        Vec3 direction = new Vec3(motion.dirX(), motion.dirY(), motion.dirZ());
        DodgeRules.DodgeContext ctx = payload.context();
        Config.Snapshot settings = ClientStaminaData.getServerConfig();

        PredictedDodge prediction = activePrediction;
        activePrediction = null;
        activePredictionAgeTicks = 0;
        ClientStaminaData.clearPredictionSnapshot();

        if (payload.predicted() && prediction != null && prediction.requestId() == payload.requestId()) {
            reconcilePredictedDodge(player, settings, dodgeType, motion, direction, ctx, prediction);
            return;
        }

        boolean swimDodge = ctx.inWater() && ctx.swimming();
        DodgeRules.applyDodgeMotion(player, direction, motion.power(), motion.upwardLift(), settings, ctx);
        DodgeCameraHandler.startDodge(dodgeType, ctx.inWater(), swimDodge);
        DodgeAnimationHandler.playDodge(player, dodgeType, swimDodge);
        if (swimDodge) {
            startClientSwimPose(player, settings);
        }
    }

    static boolean handleTimedOutConfirm(int requestId) {
        if (!consumeTimedOutRequestId(requestId)) {
            return false;
        }
        // Keep the server-synced remaining cooldown instead of overwriting it with the full duration
        if (activePrediction == null) {
            pendingRequestTicks = 0;
            ClientStaminaData.clearPredictionSnapshot();
        }
        return true;
    }

    private static void reconcilePredictedDodge(
            LocalPlayer player,
            Config.Snapshot settings,
            DodgeType dodgeType,
            DodgeConfirmPayload.MotionData motion,
            Vec3 direction,
            DodgeRules.DodgeContext ctx,
            PredictedDodge prediction
    ) {
        boolean swimDodge = ctx.inWater() && ctx.swimming();
        boolean swimChanged = swimDodge != prediction.swimDodge();
        boolean modifiedByServer = Math.abs(motion.power() - prediction.power()) > 0.05
                || Math.abs(motion.upwardLift() - prediction.upwardLift()) > 0.05
                || direction.distanceToSqr(prediction.direction()) > 0.02;
        if (modifiedByServer) {
            double preReconcileY = player.getDeltaMovement().y;
            DodgeRules.applyDodgeMotion(player, direction, motion.power(), motion.upwardLift(), settings, ctx);
            if (prediction.airDampened() && !ctx.onGround() && !swimDodge) {
                Vec3 corrected = player.getDeltaMovement();
                player.setDeltaMovement(corrected.x, preReconcileY, corrected.z);
            }
        }
        if (dodgeType != prediction.dodgeType() || swimChanged) {
            DodgeCameraHandler.startDodge(dodgeType, ctx.inWater(), swimDodge);
            DodgeAnimationHandler.playDodge(player, dodgeType, swimDodge);
        }
        if (swimChanged) {
            if (swimDodge) {
                startClientSwimPose(player, settings);
            } else {
                clearClientSwimPose(player);
                clearSplashBlend();
            }
        }
    }

    public static void rejectDodge(int requestId, Component denyMessage) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (handleTimedOutRejection(player, requestId, denyMessage)) {
            return;
        }

        pendingRequestTicks = 0;

        if (activePrediction != null && activePrediction.requestId() == requestId) {
            rollbackActivePrediction(player, activePrediction, activePredictionAgeTicks);
        }

        showDenyMessage(player, denyMessage);
    }

    private static boolean handleTimedOutRejection(LocalPlayer player, int requestId, Component denyMessage) {
        if (!consumeTimedOutRequestId(requestId)) {
            return false;
        }
        showDenyMessage(player, denyMessage);
        return true;
    }

    private static void rollbackActivePrediction(LocalPlayer player, PredictedDodge rejected, int age) {
        activePrediction = null;
        activePredictionAgeTicks = 0;

        ClientStaminaData.rollbackPrediction();
        clientCooldownTicks = Math.max(0, ClientStaminaData.getCooldownTicks());
        DodgeCameraHandler.clear();
        clearClientSwimPose(player);
        clearSplashBlend();
        if (player == null) {
            return;
        }
        DodgeAnimationHandler.stopDodge(player);
        if (age <= REJECT_RESTORE_VEL_MAX_TICKS) {
            restoreRejectedVelocity(player, rejected);
        }
    }

    private static void restoreRejectedVelocity(LocalPlayer player, PredictedDodge rejected) {
        Vec3 prev = rejected.preDodgeVelocity();
        double currentY = player.getDeltaMovement().y;
        double restoreY;
        if (rejected.swimDodge()) {
            restoreY = prev.y;
        } else if (rejected.airDampened()) {
            restoreY = Math.min(currentY, prev.y);
        } else {
            restoreY = currentY;
        }
        player.setDeltaMovement(prev.x, restoreY, prev.z);
    }

    private static void showDenyMessage(LocalPlayer player, Component denyMessage) {
        if (player != null && denyMessage != null) {
            player.displayClientMessage(denyMessage, true);
        }
    }

    public static void onSwimLeapSync(int entityId, boolean active) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && entityId == mc.player.getId()) {
            return;
        }
        if (!active) {
            REMOTE_LEAPS.remove(entityId);
            return;
        }
        int ttl = Math.max(20, ClientStaminaData.getServerConfig().getSwimLeapPoseTicks() + 10);
        float initialPitch = 0.0F;
        if (mc.level != null && mc.level.getEntity(entityId) instanceof AbstractClientPlayer remote) {
            initialPitch = computeDisplacementPitch(remote);
        }
        REMOTE_LEAPS.put(entityId, new RemoteLeapState(initialPitch, initialPitch, ttl));
    }

    public static void onClientTickPost(LocalPlayer player, boolean canConsumeInput) {
        if (clientCooldownTicks > 0) {
            clientCooldownTicks--;
        }
        if (pendingRequestTicks > 0) {
            pendingRequestTicks--;
        }
        if (activePrediction != null) {
            activePredictionAgeTicks++;
            if (activePredictionAgeTicks > PREDICTION_TIMEOUT_TICKS) {
                recordTimedOutRequestId(activePrediction.requestId());
                activePrediction = null;
                activePredictionAgeTicks = 0;
                ClientStaminaData.rollbackPrediction();
                clientCooldownTicks = Math.max(0, ClientStaminaData.getCooldownTicks());
                DodgeCameraHandler.clear();
                clearClientSwimPose(player);
                clearSplashBlend();
                if (player != null) {
                    DodgeAnimationHandler.stopDodge(player);
                }
            }
        }

        tickClientSwimPose(player);
        tickSplashBlend(player);
        tickRemoteLeaps();
        DodgeCameraHandler.tick();

        if (!canConsumeInput) {
            clearInputBuffer();
            return;
        }

        if (inputBufferTicks > 0) {
            inputBufferTicks--;
            if (!isDodgeBlocked() && player != null && tryInitiateDodge(player, bufferedForward, bufferedStrafe, false)) {
                clearInputBuffer();
            }
        }
    }

    public static void tickClientCoyoteTime(LocalPlayer player) {
        boolean invalid = player == null
                || !player.isAlive()
                || player.isSpectator()
                || player.isInWater()
                || player.isInLava()
                || player.isPassenger()
                || player.isSleeping()
                || player.getAbilities().flying
                || player.isFallFlying()
                || player.isAutoSpinAttack()
                || player.onClimbable()
                || isSwimLeaping();
        if (invalid) {
            clientCoyoteTicks = 0;
            return;
        }
        if (player.onGround()) {
            clientCoyoteTicks = DodgeRules.COYOTE_TIME_TICKS;
            return;
        }
        double dy = player.getY() - player.yo;
        if (player.input.jumping || dy > 0.08 || Math.abs(dy) > 1.0 || player.fallDistance > 1.5F) {
            clientCoyoteTicks = 0;
            return;
        }
        if (clientCoyoteTicks > 0) {
            clientCoyoteTicks--;
        }
    }

    private static int getEffectiveCoyoteTicks(LocalPlayer player) {
        if (player == null || player.onGround() || clientCoyoteTicks <= 0) {
            return clientCoyoteTicks;
        }
        double dy = player.getY() - player.yo;
        if (player.input.jumping || dy > 0.08 || Math.abs(dy) > 1.0 || player.fallDistance > 1.5F) {
            return 0;
        }
        return clientCoyoteTicks;
    }

    private static void tickRemoteLeaps() {
        if (REMOTE_LEAPS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            REMOTE_LEAPS.clear();
            return;
        }

        Iterator<Map.Entry<Integer, RemoteLeapState>> it = REMOTE_LEAPS.entrySet().iterator();
        while (it.hasNext()) {
            if (!updateRemoteLeapEntry(level, it.next())) {
                it.remove();
            }
        }
    }

    private static boolean updateRemoteLeapEntry(
            ClientLevel level,
            Map.Entry<Integer, RemoteLeapState> entry
    ) {
        Entity entity = level.getEntity(entry.getKey());
        if (!(entity instanceof AbstractClientPlayer remote) || isInvalidRemoteLeap(remote)) {
            return false;
        }
        RemoteLeapState state = entry.getValue();
        int nextTtl = state.ttlTicks() - 1;
        if (nextTtl <= 0) {
            return false;
        }
        float nextPitch = computeNextRemotePitch(remote, state.pitch());
        entry.setValue(new RemoteLeapState(nextPitch, state.pitch(), nextTtl));
        return true;
    }

    private static boolean isInvalidRemoteLeap(AbstractClientPlayer remote) {
        return remote.isRemoved()
                || !remote.isAlive()
                || remote.isInWater()
                || remote.onGround()
                || remote.isInLava()
                || remote.isFallFlying()
                || remote.isAutoSpinAttack();
    }

    private static float computeNextRemotePitch(AbstractClientPlayer remote, float currentPitch) {
        double dx = remote.getX() - remote.xo;
        double dy = remote.getY() - remote.yo;
        double dz = remote.getZ() - remote.zo;
        if (dx * dx + dy * dy + dz * dz < 1.0E-5) {
            return currentPitch;
        }
        float target = computePitchFromVector(dx, dy, dz);
        return Mth.lerp(0.55F, currentPitch, target);
    }

    private static float computeDisplacementPitch(AbstractClientPlayer remote) {
        double dx = remote.getX() - remote.xo;
        double dy = remote.getY() - remote.yo;
        double dz = remote.getZ() - remote.zo;
        if (dx * dx + dy * dy + dz * dz < 1.0E-5) {
            Vec3 vel = remote.getDeltaMovement();
            return computePitchFromVector(vel.x, vel.y, vel.z);
        }
        return computePitchFromVector(dx, dy, dz);
    }

    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = event.getEntity();
        if ((player == mc.player && mc.screen != null) || player.getPose() != Pose.SWIMMING) {
            return;
        }

        float partialTick = event.getPartialTick();
        float pitchDeg = resolveTiltAngle(mc, player, partialTick);
        if (Math.abs(pitchDeg) < 0.25F) {
            return;
        }

        float bodyYaw = player.yBodyRotO + partialTick * Mth.wrapDegrees(player.yBodyRot - player.yBodyRotO);
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        DOLPHIN_TILT_STACK.push(new TiltFrame(poseStack, player.getId()));

        poseStack.translate(0.0F, 0.3F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));
        poseStack.mulPose(Axis.YP.rotationDegrees(-(180.0F - bodyYaw)));
        poseStack.translate(0.0F, -0.3F, 0.0F);
    }

    private static float resolveTiltAngle(Minecraft mc, Player player, float partialTick) {
        if (player == mc.player) {
            if (clientSwimAirborne && !player.isInWater() && !player.onGround()) {
                return Mth.lerp(partialTick, prevArcPitch, arcPitch);
            }
            if (splashBlendTicks > 0 && player.isInWater()) {
                return Mth.lerp(partialTick, prevSplashBlendOffset, splashBlendOffset);
            }
            return 0.0F;
        }
        RemoteLeapState remoteState = REMOTE_LEAPS.get(player.getId());
        if (remoteState != null && !player.isInWater() && !player.onGround()) {
            return Mth.lerp(partialTick, remoteState.prevPitch(), remoteState.pitch());
        }
        return 0.0F;
    }

    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        TiltFrame top = DOLPHIN_TILT_STACK.peek();
        if (top != null && top.poseStack() == event.getPoseStack() && top.entityId() == event.getEntity().getId()) {
            DOLPHIN_TILT_STACK.pop().poseStack().popPose();
        }
    }

    private static void startClientSwimPose(LocalPlayer player, Config.Snapshot settings) {
        int swimTicks = settings.getSwimLeapPoseTicks();
        if (swimTicks <= 0 || player == null) {
            return;
        }
        clientSwimAirborne = false;
        clientSwimPoseTicks = SWIM_LAUNCH_WINDOW_TICKS;
        arcPitch = 0.0F;
        prevArcPitch = 0.0F;
        clearSplashBlend();
        Pose currentForced = player.getForcedPose();
        if (currentForced == null || currentForced == Pose.SWIMMING) {
            player.setForcedPose(Pose.SWIMMING);
            player.setPose(Pose.SWIMMING);
        }
    }

    private static void tickClientSwimPose(LocalPlayer player) {
        if (clientSwimPoseTicks <= 0) {
            return;
        }
        if (isInvalidSwimLeapState(player)) {
            clearClientSwimPose(player);
            return;
        }

        boolean inWater = player.isInWater();
        if (!clientSwimAirborne) {
            handleClientSwimLaunchWindow(player, inWater);
            return;
        }

        if (inWater) {
            float residualOffset = Mth.clamp(arcPitch + player.getXRot(), -75.0F, 75.0F);
            clearClientSwimPose(player);
            if (shouldResumeSwimming(player)) {
                player.setSprinting(true);
                player.setSwimming(true);
                player.setPose(Pose.SWIMMING);
                startSplashBlend(residualOffset);
            }
            return;
        }

        if (player.onGround()) {
            clearClientSwimPose(player);
            return;
        }

        if (player.input.forwardImpulse > 0.0F && canSprintOrSwim(player)) {
            player.setSprinting(true);
        }

        applyAirborneDolphinGlide(player, ClientStaminaData.getServerConfig());

        prevArcPitch = arcPitch;
        arcPitch = Mth.lerp(0.55F, arcPitch, computeVelocityPitch(player));

        clientSwimPoseTicks--;
        if (clientSwimPoseTicks == 0) {
            clearClientSwimPose(player);
        }
    }

    private static void applyAirborneDolphinGlide(LocalPlayer player, Config.Snapshot settings) {
        if (player.isNoGravity()
                || player.hasEffect(MobEffects.LEVITATION)
                || player.hasEffect(MobEffects.SLOW_FALLING)) {
            return;
        }
        double gravScale = Mth.clamp(settings.swimLeapGravityScale(), 0.2, 1.0);
        if (gravScale >= 1.0) {
            return;
        }
        Vec3 vel = player.getDeltaMovement();
        if (vel.y < 0.75) {
            double gravity = Math.min(0.08, player.getGravity());
            double lift = gravity * (1.0 - gravScale);
            player.setDeltaMovement(vel.x, vel.y + lift, vel.z);
        }
    }

    private static void startSplashBlend(float residualOffset) {
        if (Math.abs(residualOffset) < 1.0F) {
            clearSplashBlend();
            return;
        }
        splashBlendTicks = SPLASH_BLEND_DURATION_TICKS;
        splashStartOffset = residualOffset;
        splashBlendOffset = residualOffset;
        prevSplashBlendOffset = residualOffset;
    }

    private static void tickSplashBlend(LocalPlayer player) {
        if (splashBlendTicks <= 0) {
            return;
        }
        if (isInvalidSwimLeapState(player) || !player.isInWater() || player.getPose() != Pose.SWIMMING) {
            clearSplashBlend();
            return;
        }
        splashBlendTicks--;
        prevSplashBlendOffset = splashBlendOffset;
        float ratio = splashBlendTicks / SPLASH_BLEND_DURATION_F;
        splashBlendOffset = splashStartOffset * ratio * ratio;
        if (splashBlendTicks == 0) {
            clearSplashBlend();
        }
    }

    private static void clearSplashBlend() {
        splashBlendTicks = 0;
        splashStartOffset = 0.0F;
        splashBlendOffset = 0.0F;
        prevSplashBlendOffset = 0.0F;
    }

    private static boolean isInvalidSwimLeapState(LocalPlayer player) {
        return player == null
                || player.isRemoved()
                || !player.isAlive()
                || player.isPassenger()
                || player.isSleeping()
                || player.isInLava()
                || player.getAbilities().flying
                || player.isFallFlying()
                || player.isAutoSpinAttack()
                || player.onClimbable();
    }

    private static void handleClientSwimLaunchWindow(LocalPlayer player, boolean inWater) {
        if (!inWater && !player.onGround()) {
            int leapTicks = ClientStaminaData.getServerConfig().getSwimLeapPoseTicks();
            if (leapTicks > 0) {
                clientSwimAirborne = true;
                clientSwimPoseTicks = leapTicks;
                float initialPitch = computeVelocityPitch(player);
                prevArcPitch = initialPitch;
                arcPitch = initialPitch;
                return;
            }
        }
        clientSwimPoseTicks--;
        if (clientSwimPoseTicks == 0 && player.getForcedPose() == Pose.SWIMMING) {
            player.setForcedPose(null);
        }
    }

    private static float computeVelocityPitch(LocalPlayer player) {
        Vec3 vel = player.getDeltaMovement();
        return computePitchFromVector(vel.x, vel.y, vel.z);
    }

    static float computePitchFromVector(double x, double y, double z) {
        double horizSpeed = Math.hypot(x, z);
        float pitch = (float) Math.toDegrees(Math.atan2(y, Math.max(0.20, horizSpeed)));
        return Mth.clamp(pitch, -65.0F, 65.0F);
    }

    private static boolean shouldResumeSwimming(LocalPlayer player) {
        return (player.input.forwardImpulse > 0.0F || player.isSprinting()) && canSprintOrSwim(player);
    }

    private static boolean canSprintOrSwim(LocalPlayer player) {
        return player.getFoodData().getFoodLevel() > 6 || player.mayFly();
    }

    private static void clearClientSwimPose(LocalPlayer player) {
        clientSwimPoseTicks = 0;
        clientSwimAirborne = false;
        arcPitch = 0.0F;
        prevArcPitch = 0.0F;
        if (player != null && player.getForcedPose() == Pose.SWIMMING) {
            player.setForcedPose(null);
        }
    }

    public static void clearInputBuffer() {
        inputBufferTicks = 0;
        bufferedForward = 0;
        bufferedStrafe = 0;
    }

    public static boolean isDodgeBlocked() {
        return clientCooldownTicks > 0 || pendingRequestTicks > 0 || activePrediction != null;
    }

    public static void clear() {
        clientCooldownTicks = 0;
        clientCoyoteTicks = 0;
        pendingRequestTicks = 0;
        activePrediction = null;
        activePredictionAgeTicks = 0;
        TIMED_OUT_REQUEST_IDS.clear();
        REMOTE_LEAPS.clear();
        DOLPHIN_TILT_STACK.clear();
        clearInputBuffer();
        DodgeCameraHandler.clear();
        LocalPlayer player = Minecraft.getInstance().player;
        clearClientSwimPose(player);
        clearSplashBlend();
        if (player != null) {
            DodgeAnimationHandler.stopDodge(player);
        }
    }

    private static void recordTimedOutRequestId(int requestId) {
        if (requestId == 0) {
            return;
        }
        TIMED_OUT_REQUEST_IDS.remove(requestId);
        while (TIMED_OUT_REQUEST_IDS.size() >= MAX_TIMED_OUT_REQUEST_IDS) {
            TIMED_OUT_REQUEST_IDS.removeFirst();
        }
        TIMED_OUT_REQUEST_IDS.addLast(requestId);
    }

    private static boolean consumeTimedOutRequestId(int requestId) {
        return requestId != 0 && TIMED_OUT_REQUEST_IDS.remove(requestId);
    }

    private static int allocateRequestId() {
        int id = nextRequestId++;
        if (nextRequestId <= 0) {
            nextRequestId = 1;
        }
        return id;
    }

    static void resetStateForTests() {
        clientCooldownTicks = 0;
        clientCoyoteTicks = 0;
        pendingRequestTicks = 0;
        clientSwimPoseTicks = 0;
        clientSwimAirborne = false;
        arcPitch = 0.0F;
        prevArcPitch = 0.0F;
        splashBlendTicks = 0;
        splashStartOffset = 0.0F;
        splashBlendOffset = 0.0F;
        prevSplashBlendOffset = 0.0F;
        nextRequestId = 1;
        activePrediction = null;
        activePredictionAgeTicks = 0;
        TIMED_OUT_REQUEST_IDS.clear();
        REMOTE_LEAPS.clear();
        DOLPHIN_TILT_STACK.clear();
        clearInputBuffer();
        DodgeCameraHandler.clear();
    }

    static void beginPredictionForTests(int requestId, int cooldownTicks) {
        activePrediction = new PredictedDodge(
                requestId,
                DodgeType.DASH_BACK,
                new Vec3(0.0, 0.0, -1.0),
                1.0,
                0.1,
                Vec3.ZERO,
                false,
                false
        );
        activePredictionAgeTicks = 0;
        clientCooldownTicks = Math.max(0, cooldownTicks);
        pendingRequestTicks = 0;
    }

    static void setPendingRequestTicksForTests(int ticks) {
        pendingRequestTicks = Math.max(0, ticks);
    }

    static int getClientCooldownTicksForTests() {
        return clientCooldownTicks;
    }

    static int getPendingRequestTicksForTests() {
        return pendingRequestTicks;
    }

    static boolean hasActivePredictionForTests() {
        return activePrediction != null;
    }

    private record RemoteLeapState(float pitch, float prevPitch, int ttlTicks) {
    }

    private record TiltFrame(PoseStack poseStack, int entityId) {
    }

    private record PredictedDodge(
            int requestId,
            DodgeType dodgeType,
            Vec3 direction,
            double power,
            double upwardLift,
            Vec3 preDodgeVelocity,
            boolean swimDodge,
            boolean airDampened
    ) {
    }
}