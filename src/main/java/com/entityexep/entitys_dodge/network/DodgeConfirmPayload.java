package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.DodgeRules;
import com.entityexep.entitys_dodge.EntitysDodge;
import com.entityexep.entitys_dodge.api.DodgeType;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record DodgeConfirmPayload(
        int requestId,
        boolean predicted,
        int dodgeTypeOrdinal,
        MotionData motion,
        int cooldownTicks,
        DodgeRules.DodgeContext context
) implements CustomPacketPayload {

    public static final Type<DodgeConfirmPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "dodge_confirm"));

    private static final StreamCodec<ByteBuf, DodgeRules.DodgeContext> CONTEXT_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, DodgeRules.DodgeContext::onGround,
            ByteBufCodecs.BOOL, DodgeRules.DodgeContext::inWater,
            ByteBufCodecs.BOOL, DodgeRules.DodgeContext::swimming,
            DodgeRules.DodgeContext::new
    );

    public static final StreamCodec<ByteBuf, DodgeConfirmPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DodgeConfirmPayload::requestId,
            ByteBufCodecs.BOOL, DodgeConfirmPayload::predicted,
            ByteBufCodecs.VAR_INT, DodgeConfirmPayload::dodgeTypeOrdinal,
            MotionData.STREAM_CODEC, DodgeConfirmPayload::motion,
            ByteBufCodecs.VAR_INT, DodgeConfirmPayload::cooldownTicks,
            CONTEXT_CODEC, DodgeConfirmPayload::context,
            DodgeConfirmPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public DodgeType dodgeType() {
        DodgeType[] values = DodgeType.values();
        return values[Math.clamp(dodgeTypeOrdinal, 0, values.length - 1)];
    }

    public record MotionData(
            double dirX,
            double dirY,
            double dirZ,
            double power,
            double upwardLift
    ) {
        public static final StreamCodec<ByteBuf, MotionData> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, MotionData::dirX,
                ByteBufCodecs.DOUBLE, MotionData::dirY,
                ByteBufCodecs.DOUBLE, MotionData::dirZ,
                ByteBufCodecs.DOUBLE, MotionData::power,
                ByteBufCodecs.DOUBLE, MotionData::upwardLift,
                MotionData::new
        );
    }
}