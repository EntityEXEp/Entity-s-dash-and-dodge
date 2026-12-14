package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.EntitysDodge;
import com.entityexep.entitys_dodge.client.ClientStaminaData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record StaminaSyncPayload(
        int charges,
        int maxCharges,
        int regenTicks,
        int regenNeededTicks,
        int delayTicks
) implements CustomPacketPayload {

    public static final Type<StaminaSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "stamina_sync"));

    public static final StreamCodec<ByteBuf, StaminaSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StaminaSyncPayload::charges,
            ByteBufCodecs.VAR_INT, StaminaSyncPayload::maxCharges,
            ByteBufCodecs.VAR_INT, StaminaSyncPayload::regenTicks,
            ByteBufCodecs.VAR_INT, StaminaSyncPayload::regenNeededTicks,
            ByteBufCodecs.VAR_INT, StaminaSyncPayload::delayTicks,
            StaminaSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnClient(StaminaSyncPayload payload, IPayloadContext context) {
        ClientStaminaData.updateFromServer(
                payload.charges(),
                payload.maxCharges(),
                payload.regenTicks(),
                payload.regenNeededTicks(),
                payload.delayTicks()
        );
    }
}