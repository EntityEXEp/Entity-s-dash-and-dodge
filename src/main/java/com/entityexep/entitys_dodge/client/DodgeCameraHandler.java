package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.api.DodgeType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ViewportEvent;

public final class DodgeCameraHandler {
    private static final int SUBTLE_DURATION_TICKS = 8;
    private static final int FULL_ROLL_DURATION_TICKS = 14;
    private static final int SWIM_ROLL_DURATION_TICKS = 10;
    private static final int FULL_DASH_DURATION_TICKS = 9;

    private static DodgeType activeType = DodgeType.DASH_BACK;
    private static int elapsedTicks = 0;
    private static int durationTicks = 0;
    private static float lastProgress = 0.0F;
    private static boolean active = false;
    private static boolean activeInWater = false;
    private static boolean activeSwimming = false;

    private DodgeCameraHandler() {
    }

    public static void startDodge(DodgeType dodgeType, boolean inWater, boolean swimming) {
        ClientConfig.CameraMode mode = ClientConfig.CAMERA_MODE.get();
        if (mode == ClientConfig.CameraMode.STABLE) {
            clear();
            return;
        }

        activeType = dodgeType;
        activeInWater = inWater;
        activeSwimming = inWater && swimming;
        elapsedTicks = 0;
        lastProgress = 0.0F;

        if (mode == ClientConfig.CameraMode.FULL_ROLL) {
            if (activeSwimming && dodgeType.isForwardRoll()) {
                durationTicks = SWIM_ROLL_DURATION_TICKS;
            } else if (!inWater && dodgeType.isForwardRoll()) {
                durationTicks = FULL_ROLL_DURATION_TICKS;
            } else {
                durationTicks = FULL_DASH_DURATION_TICKS;
            }
        } else {
            durationTicks = SUBTLE_DURATION_TICKS;
        }
        active = true;
    }

    public static void tick() {
        if (!active) {
            return;
        }
        elapsedTicks++;
        if (elapsedTicks >= durationTicks) {
            clear();
        }
    }

    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!active || durationTicks <= 0) {
            return;
        }

        ClientConfig.CameraMode mode = ClientConfig.CAMERA_MODE.get();
        if (mode == ClientConfig.CameraMode.STABLE) {
            clear();
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }

        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        if (ClientConfig.CAMERA_FIRST_PERSON_ONLY.getAsBoolean() && !firstPerson) {
            return;
        }

        float progress;
        if (mc.isPaused()) {
            progress = lastProgress;
        } else {
            float partialTick = (float) event.getPartialTick();
            progress = Mth.clamp((elapsedTicks + partialTick) / durationTicks, 0.0F, 1.0F);
            lastProgress = progress;
        }

        if (mode == ClientConfig.CameraMode.FULL_ROLL && activeType.isForwardRoll()) {
            if (activeSwimming) {
                float rollProgress = easeFrontRoll(progress);
                event.setRoll(event.getRoll() + 360.0F * rollProgress);
                return;
            }
            if (!activeInWater) {
                float flipProgress = easeFrontRoll(progress);
                event.setPitch(event.getPitch() + 360.0F * flipProgress);
                return;
            }
        }

        float scale = (mode == ClientConfig.CameraMode.FULL_ROLL ? 1.45F : 1.0F)
                * (activeInWater ? 0.85F : 1.0F);
        float curve = Math.max(0.0F, Mth.sin((float) Math.pow(progress, 0.72) * Mth.PI));

        switch (activeType) {
            case ROLL_FORWARD -> event.setPitch(event.getPitch() + 9.0F * scale * curve);
            case DASH_BACK -> event.setPitch(event.getPitch() - 6.5F * scale * curve);
            case DASH_LEFT -> event.setRoll(event.getRoll() - 7.5F * scale * curve);
            case DASH_RIGHT -> event.setRoll(event.getRoll() + 7.5F * scale * curve);
        }
    }

    public static void clear() {
        active = false;
        activeInWater = false;
        activeSwimming = false;
        elapsedTicks = 0;
        durationTicks = 0;
        lastProgress = 0.0F;
    }

    private static float easeFrontRoll(float t) {
        float sine = 0.5F - 0.5F * Mth.cos(t * Mth.PI);
        float easeOut = 1.0F - (float) Math.pow(1.0F - t, 2.2);
        return 0.45F * sine + 0.55F * easeOut;
    }
}