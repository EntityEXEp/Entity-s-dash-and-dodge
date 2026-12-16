package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.EntitysDodge;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record DodgeConfirmPayload(
        int dodgeTypeOrdinal,
        double dirX,
        double dirY,
        double dirZ,
        double power,
        double upwardLift,
        int cooldownTicks,
        boolean onGround,
        boolean inWater,
        boolean swimming
) implements CustomPacketPayload {

    public static final Type<DodgeConfirmPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "dodge_confirm"));

    public static final StreamCodec<ByteBuf, DodgeConfirmPayload> STREAM_CODEC =
            StreamCodec.of(DodgeConfirmPayload::encode, DodgeConfirmPayload::decode);

    private static void encode(ByteBuf buf, DodgeConfirmPayload payload) {
        buf.writeInt(payload.dodgeTypeOrdinal());
        buf.writeDouble(payload.dirX());
        buf.writeDouble(payload.dirY());
        buf.writeDouble(payload.dirZ());
        buf.writeDouble(payload.power());
        buf.writeDouble(payload.upwardLift());
        buf.writeInt(payload.cooldownTicks());
        buf.writeBoolean(payload.onGround());
        buf.writeBoolean(payload.inWater());
        buf.writeBoolean(payload.swimming());
    }

    private static DodgeConfirmPayload decode(ByteBuf buf) {
        return new DodgeConfirmPayload(
                buf.readInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readInt(),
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