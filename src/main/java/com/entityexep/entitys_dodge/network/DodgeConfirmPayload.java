package com.entityexep.entitys_dodge.network;

import com.entityexep.entitys_dodge.EntitysDodge;
import com.entityexep.entitys_dodge.api.DodgeType;
import com.entityexep.entitys_dodge.client.ClientDodgeHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DodgeConfirmPayload(
        int dodgeTypeOrdinal,
        double dirX,
        double dirZ,
        double power,
        double upwardLift,
        boolean onGround
) implements CustomPacketPayload {

    public static final Type<DodgeConfirmPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "dodge_confirm"));

    public static final StreamCodec<ByteBuf, DodgeConfirmPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DodgeConfirmPayload::dodgeTypeOrdinal,
            ByteBufCodecs.DOUBLE, DodgeConfirmPayload::dirX,
            ByteBufCodecs.DOUBLE, DodgeConfirmPayload::dirZ,
            ByteBufCodecs.DOUBLE, DodgeConfirmPayload::power,
            ByteBufCodecs.DOUBLE, DodgeConfirmPayload::upwardLift,
            ByteBufCodecs.BOOL, DodgeConfirmPayload::onGround,
            DodgeConfirmPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnClient(DodgeConfirmPayload payload, IPayloadContext context) {
        DodgeType[] values = DodgeType.values();
        int idx = Math.clamp(payload.dodgeTypeOrdinal(), 0, values.length - 1);
        ClientDodgeHandler.startDodge(
                values[idx],
                payload.dirX(),
                payload.dirZ(),
                payload.power(),
                payload.upwardLift(),
                payload.onGround()
        );
    }
}