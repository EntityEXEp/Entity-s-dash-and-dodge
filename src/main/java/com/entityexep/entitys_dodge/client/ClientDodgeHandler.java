package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.api.DodgeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public class ClientDodgeHandler {
    private static int clientCooldownTicks = 0;

    private ClientDodgeHandler() {
    }

    public static void startDodge(
            DodgeType dodgeType,
            double dirX,
            double dirZ,
            double power,
            double upwardLift,
            boolean onGround
    ) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        clientCooldownTicks = Config.getCooldownTicks();

        double vy = onGround
                ? Math.max(player.getDeltaMovement().y, upwardLift)
                : player.getDeltaMovement().y;

        player.setDeltaMovement(dirX * power, vy, dirZ * power);
        if (onGround) {
            player.fallDistance = 0.0F;
        }
    }

    public static void onClientTickPre(ClientTickEvent.Pre event) {
        if (!Minecraft.getInstance().isPaused() && clientCooldownTicks > 0) {
            clientCooldownTicks--;
        }
    }

    public static void onClientTickPost(LocalPlayer player) {
        // Reserved for camera animations in the next stage
    }

    public static boolean isOnCooldown() {
        return clientCooldownTicks > 0;
    }

    public static void clear() {
        clientCooldownTicks = 0;
    }
}