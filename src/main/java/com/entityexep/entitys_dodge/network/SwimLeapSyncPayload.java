package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.EntitysDodge;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SwimLeapSyncPayload(
        int entityId,
        boolean active
) implements CustomPacketPayload {

    public static final Type<SwimLeapSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "swim_leap_sync"));

    public static final StreamCodec<ByteBuf, SwimLeapSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SwimLeapSyncPayload::entityId,
            ByteBufCodecs.BOOL, SwimLeapSyncPayload::active,
            SwimLeapSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}