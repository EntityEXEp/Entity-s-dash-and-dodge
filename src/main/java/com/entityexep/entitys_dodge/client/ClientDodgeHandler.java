package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.api.DodgeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

public class ClientDodgeHandler {
    private static final int REQUEST_TIMEOUT_TICKS = 8;

    private static int clientCooldownTicks = 0;
    private static int pendingRequestTicks = 0;

    private ClientDodgeHandler() {
    }

    public static void startDodge(
            DodgeType dodgeType,
            double dirX,
            double dirY,
            double dirZ,
            double power,
            double upwardLift,
            int cooldownTicks,
            boolean onGround,
            boolean inWater,
            boolean swimming
    ) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        clientCooldownTicks = cooldownTicks > 0 ? cooldownTicks : ClientStaminaData.getCooldownTicks();
        pendingRequestTicks = 0;

        double vy;
        if (inWater && swimming) {
            vy = dirY * power;
        } else if (onGround) {
            vy = Math.max(player.getDeltaMovement().y, upwardLift);
        } else {
            vy = player.getDeltaMovement().y;
        }

        player.setDeltaMovement(dirX * power, vy, dirZ * power);
        if (onGround) {
            player.fallDistance = 0.0F;
        }

        boolean swimDodge = inWater && swimming;
        DodgeCameraHandler.startDodge(dodgeType, inWater, swimDodge);
        DodgeAnimationHandler.playDodge(player, dodgeType, swimDodge);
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

    public static void markDodgeRequested() {
        pendingRequestTicks = REQUEST_TIMEOUT_TICKS;
    }

    public static boolean isDodgeBlocked() {
        return clientCooldownTicks > 0 || pendingRequestTicks > 0;
    }

    public static void clear() {
        clientCooldownTicks = 0;
        pendingRequestTicks = 0;
        DodgeCameraHandler.clear();
    }
}