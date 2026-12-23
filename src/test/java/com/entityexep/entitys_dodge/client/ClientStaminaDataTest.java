package com.entityexep.entitys_dodge.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.network.StaminaSyncPayload;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Uwaga: ClientStaminaData.updateFromServer(...) wywołuje ClientDodgeHandler.onServerCooldownSynced(...),
 * co aktualizuje prywatne pole clientCooldownTicks w ClientDodgeHandler (bez dotykania Minecraft.getInstance()).
 * Nie mieszaj tych testów z przyszłymi testami stanu ClientDodgeHandler bez jawnego resetu.
 */
class ClientStaminaDataTest {
    private static final float EPS = 1.0E-4F;

    @BeforeEach
    void resetState() {
        ClientStaminaData.clear();
        ClientStaminaData.updateServerRules(Config.defaultsSnapshot(), false);
    }

    @Test
    void predictedDodgeAndRollbackRestoreAuthoritativeState() {
        ClientStaminaData.updateFromServer(
                new StaminaSyncPayload.StaminaState(3, 3, 0, 41, 0),
                new StaminaSyncPayload.CooldownState(0, 25),
                false,
                0
        );
        assertTrue(ClientStaminaData.isFull());

        ClientStaminaData.onPredictedDodge(25, false);
        assertEquals(2, ClientStaminaData.getCharges());
        assertEquals(25, ClientStaminaData.getCooldownTicks());
        assertTrue(ClientStaminaData.isRegenPaused());
        assertFalse(ClientStaminaData.isFull());

        ClientStaminaData.tick();
        assertEquals(24, ClientStaminaData.getCooldownTicks());

        ClientStaminaData.rollbackPrediction();
        assertEquals(3, ClientStaminaData.getCharges());
        assertEquals(0, ClientStaminaData.getCooldownTicks());
        assertFalse(ClientStaminaData.isRegenPaused());
        assertTrue(ClientStaminaData.isFull());
    }

    @Test
    void infinitePredictedDodgeStartsCooldownWithoutConsumingStamina() {
        ClientStaminaData.updateFromServer(
                new StaminaSyncPayload.StaminaState(3, 3, 0, 41, 0),
                new StaminaSyncPayload.CooldownState(0, 25),
                false,
                0
        );

        ClientStaminaData.onPredictedDodge(25, true);
        assertEquals(3, ClientStaminaData.getCharges());
        assertEquals(25, ClientStaminaData.getCooldownTicks());
        assertFalse(ClientStaminaData.isRegenPaused());
        assertFalse(ClientStaminaData.isFull());
    }

    @Test
    void resetRegenOnDodgeControlsPartialChargeRetention() {
        // Domyślnie resetRegenOnDodge == false -> zachowuje częściowy postęp (20/41)
        ClientStaminaData.updateFromServer(
                new StaminaSyncPayload.StaminaState(2, 3, 20, 41, 0),
                new StaminaSyncPayload.CooldownState(0, 25),
                false,
                0
        );
        ClientStaminaData.onPredictedDodge(25, false);
        assertEquals(1, ClientStaminaData.getCharges());
        assertEquals(20.0F / 41.0F, ClientStaminaData.getChargeFill(1, 0.0F), EPS);
        assertEquals(0.0F, ClientStaminaData.getChargeFill(2, 0.0F), EPS);

        // resetRegenOnDodge == true -> zeruje częściowy postęp
        ClientStaminaData.clear();
        ClientStaminaData.updateServerRules(snapshotWithResetRegen(true), false);
        ClientStaminaData.updateFromServer(
                new StaminaSyncPayload.StaminaState(2, 3, 20, 41, 0),
                new StaminaSyncPayload.CooldownState(0, 25),
                false,
                0
        );
        ClientStaminaData.onPredictedDodge(25, false);
        assertEquals(1, ClientStaminaData.getCharges());
        assertEquals(0.0F, ClientStaminaData.getChargeFill(1, 0.0F), EPS);
    }

    @Test
    void spendingLastChargeUsesDepletedRegenDelay() {
        ClientStaminaData.updateFromServer(
                new StaminaSyncPayload.StaminaState(1, 3, 0, 41, 0),
                new StaminaSyncPayload.CooldownState(0, 25),
                false,
                0
        );

        ClientStaminaData.onPredictedDodge(25, false);
        assertEquals(0, ClientStaminaData.getCharges());
        // domyślnie depletedRegenDelaySeconds = 2.35s = 47 ticków
        for (int i = 0; i < 46; i++) {
            ClientStaminaData.tick();
            assertTrue(ClientStaminaData.isRegenPaused(), "Should still be paused at tick " + (i + 1));
        }
        ClientStaminaData.tick();
        assertFalse(ClientStaminaData.isRegenPaused());
    }

    @Test
    void visualRegenCapsBelowFullAndInterpolatesSmoothly() {
        ClientStaminaData.updateFromServer(
                new StaminaSyncPayload.StaminaState(2, 3, 0, 10, 0),
                new StaminaSyncPayload.CooldownState(10, 20),
                false,
                0
        );

        ClientStaminaData.tick();
        assertEquals(0.0F, ClientStaminaData.getChargeFill(2, 0.0F), EPS);
        assertEquals(0.05F, ClientStaminaData.getChargeFill(2, 0.5F), EPS);
        assertEquals(0.10F, ClientStaminaData.getChargeFill(2, 1.0F), EPS);

        assertEquals(0.50F, ClientStaminaData.getCooldownProgress(0.0F), EPS);
        assertEquals(0.475F, ClientStaminaData.getCooldownProgress(0.5F), EPS);
        assertEquals(0.45F, ClientStaminaData.getCooldownProgress(1.0F), EPS);

        for (int i = 0; i < 20; i++) {
            ClientStaminaData.tick();
        }
        assertEquals(2, ClientStaminaData.getCharges());
        assertTrue(ClientStaminaData.getChargeFill(2, 1.0F) <= 0.99F);
    }

    @Test
    void flashesKeepHudVisibleEvenWhenFull() {
        ClientStaminaData.updateFromServer(
                new StaminaSyncPayload.StaminaState(3, 3, 0, 41, 0),
                new StaminaSyncPayload.CooldownState(0, 25),
                true,
                0
        );
        assertFalse(ClientStaminaData.isFull());
        assertTrue(ClientStaminaData.getPerfectFlashProgress(0.0F) > 0.0F);

        for (int i = 0; i < 10; i++) {
            ClientStaminaData.tick();
        }
        assertTrue(ClientStaminaData.isFull());

        ClientStaminaData.triggerEmptyFlash();
        assertFalse(ClientStaminaData.isFull());
        assertTrue(ClientStaminaData.getEmptyFlashProgress(0.0F) > 0.0F);
    }

    private static Config.Snapshot snapshotWithResetRegen(boolean resetRegenOnDodge) {
        Config.Snapshot d = Config.defaultsSnapshot();
        return new Config.Snapshot(
                d.dodgePower(),
                d.rollForwardMultiplier(),
                d.dodgeUpwardLift(),
                d.cooldownSeconds(),
                d.allowInAir(),
                d.airDodgeMultiplier(),
                d.airDodgeFallDampening(),
                d.airDodgeFallDistanceReduction(),
                d.allowInWater(),
                d.waterDodgeMultiplier(),
                d.swimLeapPoseSeconds(),
                d.swimLeapGravityScale(),
                d.backstepWhenStill(),
                d.allowWhileUsingItem(),
                d.stopUsingItemOnDodge(),
                d.allowWhileSneaking(),
                d.allowHybridPrediction(),
                d.maxStaminaCharges(),
                d.staminaRegenSeconds(),
                d.staminaRegenDelaySeconds(),
                d.depletedRegenDelaySeconds(),
                resetRegenOnDodge,
                d.infiniteStaminaInCreative(),
                d.enableHungerPenalty(),
                d.weakDodgeHungerThreshold(),
                d.weakDodgeMultiplier(),
                d.weakDodgeRegenPenalty(),
                d.blockDodgeHungerThreshold(),
                d.dodgeExhaustion(),
                d.enableArmorWeight(),
                d.armorToughnessWeight(),
                d.armorPowerPenaltyMax(),
                d.armorRegenPenaltyMax(),
                d.iFrameSeconds(),
                d.enablePerfectDodge(),
                d.perfectDodgeStaminaRefund(),
                d.perfectDodgeSpeedSeconds(),
                d.perfectDodgeParticles(),
                d.perfectDodgeSound()
        );
    }
}