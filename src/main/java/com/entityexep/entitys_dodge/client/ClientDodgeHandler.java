package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.DodgeRules;
import com.entityexep.entitys_dodge.api.DodgeEvent;
import com.entityexep.entitys_dodge.api.DodgeType;
import com.entityexep.entitys_dodge.network.DodgeConfirmPayload;
import com.entityexep.entitys_dodge.network.DodgeRequestPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ClientDodgeHandler {
    private static final int REQUEST_TIMEOUT_TICKS = 8;
    private static final int SWIM_LAUNCH_WINDOW_TICKS = 10;
    private static final int SPLASH_BLEND_DURATION_TICKS = 8;
    private static final float SPLASH_BLEND_DURATION_F = 8.0F;

    private static int clientCooldownTicks = 0;
    private static int pendingRequestTicks = 0;
    private static int clientSwimPoseTicks = 0;
    private static boolean clientSwimAirborne = false;
    private static float arcPitch = 0.0F;
    private static float prevArcPitch = 0.0F;
    private static int splashBlendTicks = 0;
    private static float splashStartOffset = 0.0F;
    private static float splashBlendOffset = 0.0F;
    private static float prevSplashBlendOffset = 0.0F;
    private static boolean dolphinTiltPushed = false;
    private static int inputBufferTicks = 0;
    private static int bufferedForward = 0;
    private static int bufferedStrafe = 0;
    private static int nextRequestId = 1;
    private static PredictedDodge activePrediction = null;

    private ClientDodgeHandler() {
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
        if (isDodgeBlocked() && hasStamina && DodgeRules.canDodgeInState(player, settings)) {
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

        if (!DodgeRules.canDodgeInState(player, settings)) {
            if (flashIfUnavailable && DodgeRules.isBlockedByHunger(player, settings)) {
                ClientStaminaData.triggerEmptyFlash();
            }
            return false;
        }

        return dispatchValidatedDodge(player, settings, fwd, str, infinite);
    }

    private static boolean dispatchValidatedDodge(
            LocalPlayer player,
            Config.Snapshot settings,
            int fwd,
            int str,
            boolean infinite
    ) {
        DodgeType dodgeType = DodgeType.fromInput(fwd, str);
        DodgeRules.DodgeContext ctx = new DodgeRules.DodgeContext(
                player.onGround(),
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

        DodgeRules.applyDodgeMotion(player, direction, power, settings.dodgeUpwardLift(), settings, ctx);
        DodgeCameraHandler.startDodge(dodgeType, ctx.inWater(), swimDodge);
        DodgeAnimationHandler.playDodge(player, dodgeType, swimDodge);
        if (swimDodge) {
            startClientSwimPose(player, settings);
        }

        clientCooldownTicks = cooldown;
        ClientStaminaData.onPredictedDodge(cooldown, infinite);
        activePrediction = new PredictedDodge(requestId, dodgeType, direction, power, settings.dodgeUpwardLift());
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

    private static void reconcilePredictedDodge(
            LocalPlayer player,
            Config.Snapshot settings,
            DodgeType dodgeType,
            DodgeConfirmPayload.MotionData motion,
            Vec3 direction,
            DodgeRules.DodgeContext ctx,
            PredictedDodge prediction
    ) {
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
    }

    public static void rejectDodge(int requestId, Component denyMessage) {
        LocalPlayer player = Minecraft.getInstance().player;
        pendingRequestTicks = 0;

        if (activePrediction != null && activePrediction.requestId() == requestId) {
            activePrediction = null;
            clientCooldownTicks = 0;
            DodgeCameraHandler.clear();
            clearClientSwimPose(player);
            clearSplashBlend();
            if (player != null) {
                DodgeAnimationHandler.stopDodge(player);
                player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
            }
        }

        if (player != null && denyMessage != null) {
            player.displayClientMessage(denyMessage, true);
        }
    }

    public static void onClientTickPost(LocalPlayer player, boolean canConsumeInput) {
        if (clientCooldownTicks > 0) {
            clientCooldownTicks--;
        }
        if (pendingRequestTicks > 0) {
            pendingRequestTicks--;
        }

        tickClientSwimPose(player);
        tickSplashBlend(player);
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

    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        dolphinTiltPushed = false;
        Minecraft mc = Minecraft.getInstance();
        Player player = event.getEntity();
        if (mc.screen != null || player != mc.player || player.getPose() != Pose.SWIMMING) {
            return;
        }

        float partialTick = event.getPartialTick();
        float pitchDeg = resolveTiltAngle(player, partialTick);
        if (Math.abs(pitchDeg) < 0.25F) {
            return;
        }

        float bodyYaw = player.yBodyRotO + partialTick * Mth.wrapDegrees(player.yBodyRot - player.yBodyRotO);
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        dolphinTiltPushed = true;

        poseStack.translate(0.0F, 0.3F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));
        poseStack.mulPose(Axis.YP.rotationDegrees(-(180.0F - bodyYaw)));
        poseStack.translate(0.0F, -0.3F, 0.0F);
    }

    private static float resolveTiltAngle(Player player, float partialTick) {
        if (clientSwimAirborne && !player.isInWater() && !player.onGround()) {
            return Mth.lerp(partialTick, prevArcPitch, arcPitch);
        }
        if (splashBlendTicks > 0 && player.isInWater()) {
            return Mth.lerp(partialTick, prevSplashBlendOffset, splashBlendOffset);
        }
        return 0.0F;
    }

    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        if (dolphinTiltPushed) {
            dolphinTiltPushed = false;
            event.getPoseStack().popPose();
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
        double horizSpeed = Math.hypot(vel.x, vel.z);
        float pitch = (float) Math.toDegrees(Math.atan2(vel.y, Math.max(0.20, horizSpeed)));
        return Mth.clamp(pitch, -65.0F, 65.0F);
    }

    private static boolean shouldResumeSwimming(LocalPlayer player) {
        return (player.input.forwardImpulse > 0.0F || player.isSprinting()) && canSprintOrSwim(player);
    }

    private static boolean canSprintOrSwim(LocalPlayer player) {
        return player.getFoodData().getFoodLevel() > 6 || player.getAbilities().mayfly;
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
        return clientCooldownTicks > 0 || pendingRequestTicks > 0;
    }

    public static void clear() {
        clientCooldownTicks = 0;
        pendingRequestTicks = 0;
        activePrediction = null;
        clearInputBuffer();
        DodgeCameraHandler.clear();
        LocalPlayer player = Minecraft.getInstance().player;
        clearClientSwimPose(player);
        clearSplashBlend();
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