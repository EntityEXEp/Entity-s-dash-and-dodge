package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.EntitysDodge;
import com.entityexep.entitys_dodge.client.ClientStaminaData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ServerConfigSyncPayload(
        int cooldownTicks,
        int blockDodgeHungerThreshold,
        boolean infiniteInCreative,
        boolean allowInAir,
        boolean allowInWater,
        boolean backstepWhenStill
) implements CustomPacketPayload {

    public static final Type<ServerConfigSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "server_config_sync"));

    public static final StreamCodec<ByteBuf, ServerConfigSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ServerConfigSyncPayload::cooldownTicks,
            ByteBufCodecs.VAR_INT, ServerConfigSyncPayload::blockDodgeHungerThreshold,
            ByteBufCodecs.BOOL, ServerConfigSyncPayload::infiniteInCreative,
            ByteBufCodecs.BOOL, ServerConfigSyncPayload::allowInAir,
            ByteBufCodecs.BOOL, ServerConfigSyncPayload::allowInWater,
            ByteBufCodecs.BOOL, ServerConfigSyncPayload::backstepWhenStill,
            ServerConfigSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnClient(ServerConfigSyncPayload payload, IPayloadContext context) {
        ClientStaminaData.updateServerRules(
                payload.cooldownTicks(),
                payload.blockDodgeHungerThreshold(),
                payload.infiniteInCreative(),
                payload.allowInAir(),
                payload.allowInWater(),
                payload.backstepWhenStill()
        );
    }
}