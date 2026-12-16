package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.api.DodgeType;
import com.entityexep.entitys_dodge.network.DodgeAnimSyncPayload;
import com.entityexep.entitys_dodge.network.DodgeConfirmPayload;
import com.entityexep.entitys_dodge.network.ServerConfigSyncPayload;
import com.entityexep.entitys_dodge.network.StaminaSyncPayload;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class ClientPayloadHandler {
    private ClientPayloadHandler() {
    }

    public static void registerClientHandlers(PayloadRegistrar registrar) {
        registrar.playToClient(
                StaminaSyncPayload.TYPE,
                StaminaSyncPayload.STREAM_CODEC,
                (payload, context) -> handleStaminaSync(payload)
        );
        registrar.playToClient(
                DodgeConfirmPayload.TYPE,
                DodgeConfirmPayload.STREAM_CODEC,
                (payload, context) -> handleDodgeConfirm(payload)
        );
        registrar.playToClient(
                ServerConfigSyncPayload.TYPE,
                ServerConfigSyncPayload.STREAM_CODEC,
                (payload, context) -> handleServerConfigSync(payload)
        );
        registrar.playToClient(
                DodgeAnimSyncPayload.TYPE,
                DodgeAnimSyncPayload.STREAM_CODEC,
                (payload, context) -> handleDodgeAnimSync(payload)
        );
    }

    private static void handleStaminaSync(StaminaSyncPayload payload) {
        ClientStaminaData.updateFromServer(
                payload.charges(),
                payload.maxCharges(),
                payload.regenTicks(),
                payload.regenNeededTicks(),
                payload.delayTicks()
        );
    }

    private static void handleDodgeConfirm(DodgeConfirmPayload payload) {
        ClientDodgeHandler.startDodge(
                DodgeType.fromOrdinal(payload.dodgeTypeOrdinal()),
                payload.dirX(),
                payload.dirY(),
                payload.dirZ(),
                payload.power(),
                payload.upwardLift(),
                payload.cooldownTicks(),
                payload.onGround(),
                payload.inWater(),
                payload.swimming()
        );
    }

    private static void handleServerConfigSync(ServerConfigSyncPayload payload) {
        ClientStaminaData.updateServerRules(
                payload.cooldownTicks(),
                payload.blockDodgeHungerThreshold(),
                payload.infiniteInCreative(),
                payload.allowInAir(),
                payload.allowInWater(),
                payload.backstepWhenStill(),
                payload.allowWhileUsingItem()
        );
    }

    private static void handleDodgeAnimSync(DodgeAnimSyncPayload payload) {
        DodgeAnimationHandler.playRemoteDodge(
                payload.entityId(),
                payload.dodgeTypeOrdinal(),
                payload.swimming()
        );
    }
}