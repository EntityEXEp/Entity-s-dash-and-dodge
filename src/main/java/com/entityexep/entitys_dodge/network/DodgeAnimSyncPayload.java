package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.EntitysDodge;
import com.entityexep.entitys_dodge.client.DodgeAnimationHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DodgeAnimSyncPayload(
        int entityId,
        int dodgeTypeOrdinal,
        boolean swimming
) implements CustomPacketPayload {

    public static final Type<DodgeAnimSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "dodge_anim_sync"));

    public static final StreamCodec<ByteBuf, DodgeAnimSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DodgeAnimSyncPayload::entityId,
            ByteBufCodecs.VAR_INT, DodgeAnimSyncPayload::dodgeTypeOrdinal,
            ByteBufCodecs.BOOL, DodgeAnimSyncPayload::swimming,
            DodgeAnimSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnClient(DodgeAnimSyncPayload payload, IPayloadContext context) {
        DodgeAnimationHandler.playRemoteDodge(payload.entityId(), payload.dodgeTypeOrdinal(), payload.swimming());
    }
}