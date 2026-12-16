package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.EntitysDodge;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ServerConfigSyncPayload(
        int cooldownTicks,
        int blockDodgeHungerThreshold,
        boolean infiniteInCreative,
        boolean allowInAir,
        boolean allowInWater,
        boolean backstepWhenStill,
        boolean allowWhileUsingItem
) implements CustomPacketPayload {

    public static final Type<ServerConfigSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "server_config_sync"));

    public static final StreamCodec<ByteBuf, ServerConfigSyncPayload> STREAM_CODEC =
            StreamCodec.of(ServerConfigSyncPayload::encode, ServerConfigSyncPayload::decode);

    private static void encode(ByteBuf buf, ServerConfigSyncPayload payload) {
        buf.writeInt(payload.cooldownTicks());
        buf.writeInt(payload.blockDodgeHungerThreshold());
        buf.writeBoolean(payload.infiniteInCreative());
        buf.writeBoolean(payload.allowInAir());
        buf.writeBoolean(payload.allowInWater());
        buf.writeBoolean(payload.backstepWhenStill());
        buf.writeBoolean(payload.allowWhileUsingItem());
    }

    private static ServerConfigSyncPayload decode(ByteBuf buf) {
        return new ServerConfigSyncPayload(
                buf.readInt(),
                buf.readInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}