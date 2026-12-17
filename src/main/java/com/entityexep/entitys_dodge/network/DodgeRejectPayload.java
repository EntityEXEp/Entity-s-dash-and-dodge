package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.EntitysDodge;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record DodgeRejectPayload(
        int requestId,
        Optional<Component> denyMessage
) implements CustomPacketPayload {

    public static final Type<DodgeRejectPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "dodge_reject"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DodgeRejectPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DodgeRejectPayload::requestId,
            ComponentSerialization.OPTIONAL_STREAM_CODEC, DodgeRejectPayload::denyMessage,
            DodgeRejectPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}