package com.entityexep.entitys_dodge.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.DodgeRules;
import com.entityexep.entitys_dodge.api.DodgeType;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.Test;

class NetworkCodecTest {
    private static final int SNAPSHOT_BOOLEAN_COUNT = 14;

    @Test
    void configSnapshotRoundTripsUniqueNumericFieldsAndEveryBooleanPosition() {
        // Testuje unikalne wartości double/int oraz każde z 14 pól boolean osobno,
        // aby wykryć zamianę dowolnej pary pól tego samego typu w writeToBuf/readFromBuf.
        for (int flipIndex = 0; flipIndex < SNAPSHOT_BOOLEAN_COUNT; flipIndex++) {
            assertRoundTrip(Config.Snapshot.STREAM_CODEC, snapshotWithSingleTrueBoolean(flipIndex));
        }
    }

    @Test
    void byteBufPayloadsRoundTripCleanly() {
        Config.Snapshot snap = Config.defaultsSnapshot();

        assertRoundTrip(
                ServerConfigSyncPayload.STREAM_CODEC,
                new ServerConfigSyncPayload(snap, true)
        );
        assertRoundTrip(
                StaminaSyncPayload.STREAM_CODEC,
                new StaminaSyncPayload(
                        new StaminaSyncPayload.StaminaState(2, 5, 13, 41, 11),
                        new StaminaSyncPayload.CooldownState(17, 25),
                        true,
                        42
                )
        );
        assertRoundTrip(
                DodgeRequestPayload.STREAM_CODEC,
                new DodgeRequestPayload(99, 1, -1, 135.5F, -22.25F, true)
        );
        assertRoundTrip(
                DodgeConfirmPayload.STREAM_CODEC,
                new DodgeConfirmPayload(
                        99,
                        true,
                        DodgeType.DASH_RIGHT.ordinal(),
                        new DodgeConfirmPayload.MotionData(0.5, 0.1, -0.8, 1.15, 0.10),
                        25,
                        new DodgeRules.DodgeContext(false, true, true)
                )
        );
        assertRoundTrip(
                DodgeAnimSyncPayload.STREAM_CODEC,
                new DodgeAnimSyncPayload(12345, DodgeType.DASH_LEFT.ordinal(), true)
        );
        assertRoundTrip(
                SwimLeapSyncPayload.STREAM_CODEC,
                new SwimLeapSyncPayload(12345, true)
        );
    }

    @Test
    void rejectPayloadRoundTripsWithEmptyLiteralAndTranslatableMessages() {
        assertRegistryRoundTrip(
                DodgeRejectPayload.STREAM_CODEC,
                new DodgeRejectPayload(7, Optional.empty())
        );
        assertRegistryRoundTrip(
                DodgeRejectPayload.STREAM_CODEC,
                new DodgeRejectPayload(8, Optional.of(Component.literal("Denied")))
        );
        assertRegistryRoundTrip(
                DodgeRejectPayload.STREAM_CODEC,
                new DodgeRejectPayload(9, Optional.of(Component.translatable("commands.entitys_dodge.max.set", "Alex", 5)))
        );
    }

    @Test
    void clampsInvalidDodgeTypeOrdinals() {
        assertEquals(DodgeType.ROLL_FORWARD, new DodgeAnimSyncPayload(1, -5, false).dodgeType());
        assertEquals(DodgeType.DASH_RIGHT, new DodgeAnimSyncPayload(1, 99, false).dodgeType());

        DodgeConfirmPayload.MotionData zero = new DodgeConfirmPayload.MotionData(0, 0, 0, 1, 0);
        DodgeRules.DodgeContext ctx = new DodgeRules.DodgeContext(true, false, false);
        assertEquals(DodgeType.ROLL_FORWARD, new DodgeConfirmPayload(1, false, -1, zero, 10, ctx).dodgeType());
        assertEquals(DodgeType.DASH_RIGHT, new DodgeConfirmPayload(1, false, 42, zero, 10, ctx).dodgeType());
    }

    private static Config.Snapshot snapshotWithSingleTrueBoolean(int trueIndex) {
        boolean[] b = new boolean[SNAPSHOT_BOOLEAN_COUNT];
        b[trueIndex] = true;
        return new Config.Snapshot(
                1.01, 1.02, 0.13, 1.24,
                b[0],
                0.45, 0.76, 3.57,
                b[1],
                0.88, 1.59, 0.61,
                b[2], b[3], b[4], b[5], b[6],
                7,
                2.11, 0.52, 2.33,
                b[7], b[8], b[9],
                9,
                0.64, 1.29,
                4,
                0.27,
                b[10],
                0.51, 0.26, 0.42, 0.37,
                b[11],
                2,
                1.55,
                b[12], b[13]
        );
    }

    private static <T> void assertRoundTrip(StreamCodec<ByteBuf, T> codec, T value) {
        ByteBuf buf = Unpooled.buffer();
        try {
            codec.encode(buf, value);
            T decoded = codec.decode(buf);
            assertEquals(value, decoded);
            assertEquals(0, buf.readableBytes(), "Buffer should be fully consumed for " + value.getClass().getSimpleName());
        } finally {
            buf.release();
        }
    }

    private static <T> void assertRegistryRoundTrip(StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
                Unpooled.buffer(),
                RegistryAccess.EMPTY,
                ConnectionType.NEOFORGE
        );
        try {
            codec.encode(buf, value);
            T decoded = codec.decode(buf);
            assertEquals(value, decoded);
            assertEquals(0, buf.readableBytes(), "Buffer should be fully consumed for " + value.getClass().getSimpleName());
        } finally {
            buf.release();
        }
    }
}