package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.EntitysDodge;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ServerConfigSyncPayload(
        Config.Snapshot snapshot,
        boolean worldOverrideActive
) implements CustomPacketPayload {

    public static final Type<ServerConfigSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "server_config_sync"));

    public static final StreamCodec<ByteBuf, ServerConfigSyncPayload> STREAM_CODEC = StreamCodec.composite(
            Config.Snapshot.STREAM_CODEC, ServerConfigSyncPayload::snapshot,
            ByteBufCodecs.BOOL, ServerConfigSyncPayload::worldOverrideActive,
            ServerConfigSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}