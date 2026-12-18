package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.network.DodgeAnimSyncPayload;
import com.entityexep.entitys_dodge.network.DodgeConfirmPayload;
import com.entityexep.entitys_dodge.network.DodgeRejectPayload;
import com.entityexep.entitys_dodge.network.ServerConfigSyncPayload;
import com.entityexep.entitys_dodge.network.StaminaSyncPayload;
import com.entityexep.entitys_dodge.network.SwimLeapSyncPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class ClientPayloadHandler {
    private ClientPayloadHandler() {
    }

    public static void handleStaminaSync(StaminaSyncPayload payload, IPayloadContext context) {
        ClientStaminaData.updateFromServer(
                payload.stamina(),
                payload.cooldown(),
                payload.perfectDodgeFlash()
        );
    }

    public static void handleServerConfigSync(ServerConfigSyncPayload payload, IPayloadContext context) {
        ClientStaminaData.updateServerRules(payload.snapshot(), payload.worldOverrideActive());
    }

    public static void handleDodgeConfirm(DodgeConfirmPayload payload, IPayloadContext context) {
        ClientDodgeHandler.confirmDodge(payload);
    }

    public static void handleDodgeReject(DodgeRejectPayload payload, IPayloadContext context) {
        ClientDodgeHandler.rejectDodge(payload.requestId(), payload.denyMessage().orElse(null));
    }

    public static void handleDodgeAnimSync(DodgeAnimSyncPayload payload, IPayloadContext context) {
        DodgeAnimationHandler.playRemoteDodge(payload.entityId(), payload.dodgeType(), payload.swimming());
    }

    public static void handleSwimLeapSync(SwimLeapSyncPayload payload, IPayloadContext context) {
        ClientDodgeHandler.onSwimLeapSync(payload.entityId(), payload.active());
    }
}