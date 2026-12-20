package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.EntitysDodge;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record StaminaSyncPayload(
        StaminaState stamina,
        CooldownState cooldown,
        boolean perfectDodgeFlash,
        int lastProcessedRequestId
) implements CustomPacketPayload {

    public static final Type<StaminaSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "stamina_sync"));

    public static final StreamCodec<ByteBuf, StaminaSyncPayload> STREAM_CODEC = StreamCodec.composite(
            StaminaState.STREAM_CODEC, StaminaSyncPayload::stamina,
            CooldownState.STREAM_CODEC, StaminaSyncPayload::cooldown,
            ByteBufCodecs.BOOL, StaminaSyncPayload::perfectDodgeFlash,
            ByteBufCodecs.VAR_INT, StaminaSyncPayload::lastProcessedRequestId,
            StaminaSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record StaminaState(
            int charges,
            int maxCharges,
            int regenTicks,
            int regenNeededTicks,
            int delayTicks
    ) {
        public static final StreamCodec<ByteBuf, StaminaState> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, StaminaState::charges,
                ByteBufCodecs.VAR_INT, StaminaState::maxCharges,
                ByteBufCodecs.VAR_INT, StaminaState::regenTicks,
                ByteBufCodecs.VAR_INT, StaminaState::regenNeededTicks,
                ByteBufCodecs.VAR_INT, StaminaState::delayTicks,
                StaminaState::new
        );
    }

    public record CooldownState(
            int ticks,
            int maxTicks
    ) {
        public static final StreamCodec<ByteBuf, CooldownState> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CooldownState::ticks,
                ByteBufCodecs.VAR_INT, CooldownState::maxTicks,
                CooldownState::new
        );
    }
}